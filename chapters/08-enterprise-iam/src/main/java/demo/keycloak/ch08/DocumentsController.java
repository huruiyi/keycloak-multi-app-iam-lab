package demo.keycloak.ch08;

import static demo.keycloak.ch08.Documents.Input;
import static demo.keycloak.ch08.Documents.Row;

import jakarta.servlet.http.HttpSession;

import org.springframework.context.annotation.Profile;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@Profile("!center")
@RequestMapping("/api")
class DocumentsController {
    private final Documents service;

    DocumentsController(Documents service) {
        this.service = service;
    }

    @GetMapping("/me")
    Decision me(Authentication auth, HttpSession session) {
        return service.me(auth, session);
    }

    @PostMapping("/tenant")
    Decision switchTenant(Authentication auth, HttpSession session, @RequestParam long tenant) {
        return service.switchTenant(auth, session, tenant);
    }

    @GetMapping("/documents/{code}")
    Map<String, Object> records(
            Authentication auth,
            HttpSession session,
            @PathVariable String code,
            @RequestParam int tenant,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "") String q,
            @RequestParam(defaultValue = "") String status) {
        return service.records(auth, session, code, tenant, page, q, status);
    }

    @GetMapping("/documents/{code}/export")
    List<Row> export(
            Authentication auth,
            HttpSession session,
            @PathVariable String code,
            @RequestParam int tenant) {
        return service.export(auth, session, code, tenant);
    }

    @PostMapping("/documents/{code}")
    void create(
            Authentication auth,
            HttpSession session,
            @PathVariable String code,
            @RequestParam int tenant,
            @RequestBody Input data) {
        service.create(auth, session, code, tenant, data);
    }

    @PostMapping("/documents/{code}/import")
    void batch(
            Authentication auth,
            HttpSession session,
            @PathVariable String code,
            @RequestParam int tenant,
            @RequestBody List<Input> rows) {
        service.batch(auth, session, code, tenant, rows);
    }

    @PutMapping("/documents/{code}/{id}")
    void edit(
            Authentication auth,
            HttpSession session,
            @PathVariable String code,
            @PathVariable long id,
            @RequestParam int tenant,
            @RequestParam int version,
            @RequestBody Input input) {
        service.edit(auth, session, code, id, tenant, version, input);
    }

    @DeleteMapping("/documents/{code}/{id}")
    void delete(
            Authentication auth,
            HttpSession session,
            @PathVariable String code,
            @PathVariable long id,
            @RequestParam int tenant,
            @RequestParam int version) {
        service.delete(auth, session, code, id, tenant, version);
    }

    @PostMapping("/documents/{code}/{id}/{action:approve|reject}")
    void approve(
            Authentication auth,
            HttpSession session,
            @PathVariable String code,
            @PathVariable long id,
            @PathVariable String action,
            @RequestParam int tenant,
            @RequestParam int version) {
        service.approve(auth, session, code, id, action, tenant, version);
    }
}
