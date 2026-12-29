"""Lab-only, fixed upstreams; never logs credentials, request bodies or SQL.
One-shot switches are reachable solely on the internal Compose network.
"""
import http.client
import http.server
import socket
import socketserver
import struct
import threading

class Switch:
    def __init__(self):
        self.lock = threading.Lock()
        self.armed = set()
        self.hits = {}
    def arm(self, name):
        with self.lock:
            self.armed.add(name)
    def take(self, name):
        with self.lock:
            if name not in self.armed:
                return False
            self.armed.remove(name)
            self.hits[name] = self.hits.get(name, 0) + 1
            return True
    def count(self, name):
        with self.lock:
            return self.hits.get(name, 0)

switch = Switch()
allowed = {"commit", "delete", "create"} | {"http" + str(n) for n in (400,401,403,429,500,503)}
class Control(http.server.BaseHTTPRequestHandler):
    def log_message(self, *args):
        pass
    def do_POST(self):
        name = self.path.removeprefix("/arm/")
        if name not in allowed:
            self.send_error(404); return
        switch.arm(name)
        self.send_response(204); self.end_headers()
    def do_GET(self):
        name = self.path.removeprefix("/hits/")
        if name not in allowed:
            self.send_error(404); return
        body = str(switch.count(name)).encode()
        self.send_response(200); self.send_header("Content-Length",str(len(body))); self.end_headers()
        self.wfile.write(body)

class KeycloakProxy(http.server.BaseHTTPRequestHandler):
    protocol_version = "HTTP/1.1"
    def log_message(self, *args):
        pass
    def bridge(self):
        is_create = self.command == "POST" and self.path.split("?")[0] == "/admin/realms/registration-lab/users"
        is_delete = self.command == "DELETE" and self.path.startswith("/admin/realms/registration-lab/users/")
        body = self.rfile.read(int(self.headers.get("Content-Length",0)))
        if is_create:
            for status in (400,401,403,429,500,503):
                if switch.take("http"+str(status)):
                    self.send_response(status); self.send_header("Content-Length","0"); self.end_headers(); return
        conn = http.client.HTTPConnection("keycloak",8080,timeout=30)
        try:
            hdr = {k:v for k,v in self.headers.items() if k.lower() not in ("connection","transfer-encoding")}
            conn.request(self.command,self.path,body=body,headers=hdr)
            result = conn.getresponse()
            payload = result.read()
            if (is_delete and result.status in (204,404) and switch.take("delete")
                    or is_create and result.status==201 and switch.take("create")):
                # The upstream completed successfully; deliberately drop its response.
                self.close_connection=True
                try: self.connection.shutdown(socket.SHUT_RDWR)
                except OSError: pass
                return
            self.send_response(result.status)
            for k,v in result.getheaders():
                if k.lower() not in ("content-length","transfer-encoding","connection","server","date"):
                    self.send_header(k,v)
            self.send_header("Content-Length",str(len(payload)));self.end_headers()
            if payload: self.wfile.write(payload)
        except (OSError,http.client.HTTPException):
            self.close_connection=True
        finally:
            conn.close()
    do_GET=do_POST=do_PUT=do_DELETE=bridge

class PgProxy(socketserver.BaseRequestHandler):
    def handle(self):
        try: upstream=socket.create_connection(("postgres",5432),timeout=10);upstream.settimeout(None)
        except OSError: return
        client=self.request
        def close_both():
            for s in (client,upstream):
                try:s.shutdown(socket.SHUT_RDWR)
                except OSError:pass
        def front():
            try:
                while True:
                    data=client.recv(65536)
                    if not data:break
                    upstream.sendall(data)
            except OSError:pass
            finally:close_both()
        def read_exact(n):
            data=bytearray()
            while len(data)<n:
                more=upstream.recv(n-len(data))
                if not more:raise EOFError
                data.extend(more)
            return bytes(data)
        reader=threading.Thread(target=front,daemon=True);reader.start()
        try:
            # Test datasource sets sslmode=disable and gssEncMode=disable.
            # Server messages start with type + length after plaintext startup.
            while True:
                head=read_exact(5)
                size=struct.unpack("!I",head[1:])[0]-4
                if not 0<=size<64*1024*1024:raise EOFError
                payload=read_exact(size)
                if head[:1]==b"C" and payload==b"COMMIT\0" and switch.take("commit"):
                    # Server emitted COMMIT command-complete; do not relay ACK.
                    break
                client.sendall(head+payload)
        except (EOFError,OSError):pass
        finally:close_both();upstream.close();reader.join(timeout=1)
class PgServer(socketserver.ThreadingTCPServer):
    allow_reuse_address=True
    daemon_threads=True

if __name__=="__main__":
    for server in (PgServer(("0.0.0.0",5432),PgProxy),
                   http.server.ThreadingHTTPServer(("0.0.0.0",8080),KeycloakProxy)):
        threading.Thread(target=server.serve_forever,daemon=True).start()
    http.server.ThreadingHTTPServer(("0.0.0.0",8099),Control).serve_forever()
