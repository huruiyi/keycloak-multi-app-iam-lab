package demo.keycloak.ch08;

import java.math.BigDecimal;
import java.util.*;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;
import jakarta.servlet.http.HttpSession;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@Profile("!center")
@RequestMapping("/api")
class Documents {
    private final JdbcClient db;
    private final CenterClient center;

    private final JsonMapper json;

    Documents(JdbcClient db,CenterClient center,JsonMapper json) {
        this.db=db;
        this.center=center;
        this.json=json;
    }

    private BusinessLayout layout(String code,String action) {
        var layout=BusinessLayout.load(db,json,code);
        if (!layout.supports(action)) throw new ResponseStatusException(HttpStatus.FORBIDDEN,"此列表不支持该操作。");
        return layout;
    }

    @GetMapping("/me")
    Decision me(Authentication auth,HttpSession session) {
        return center.authorize(auth,(Long)session.getAttribute("tenant"));
    }

    @PostMapping("/tenant")
    Decision switchTenant(Authentication auth,HttpSession session,@RequestParam long tenant) {
        if(tenant<=0) throw denied();
        var d=center.authorize(auth,tenant);
        session.setAttribute("tenant",tenant);
        return d;
    }

    private Decision authorize(Authentication auth,HttpSession session,int tenant,String code,String action) {
        var d=me(auth,session);
        if(d.tenant()!=tenant) throw new ResponseStatusException(HttpStatus.CONFLICT,"租户已切换，请刷新页面。");
        d.require(code,"read");
        d.require(code,action);
        return d;
    }

    record Input(String title,BigDecimal amount,Map<String,String> details) {}
    record Doc(long id,int org,String subject,String author,String title,BigDecimal amount,
               String status,String reviewer,int version,String details) {}
    record Row(long id,int org,String author,String title,BigDecimal amount,String status,String reviewer,
               int version,Map<String,String> details,boolean editAmount,List<String> actions) {}

    private List<Row> list(Decision d,String code,BusinessLayout layout,boolean export) {
        // 先限定当前租户和业务资源，然后逐行做查看、导出、字段和状态校验。
        var docs=db.sql("""
            select id,org,subject,author,title,amount,status,reviewer,version,cast(details as text) as details from document
            where tenant=? and resource=? order by id desc
            """).params(d.tenant(),code).query(Doc.class).list();
        List<Row> result=new ArrayList<>();
        for (Doc doc:docs) {
            int amount=d.field(code,"read",doc.subject,doc.org);
            if (export) amount=Math.min(amount,d.field(code,"export",doc.subject,doc.org));
            if (amount<0) continue;
            var allowed=List.of("update","delete","approve","reject").stream()
                .filter(action->available(layout,doc,action) && d.allows(code,action,doc.subject,doc.org)).toList();
            result.add(new Row(doc.id,doc.org,doc.author,doc.title,amount>0 && layout.amountLabel()!=null ? doc.amount:null,
                layout.workflow()?doc.status:null, layout.workflow()?doc.reviewer:null,doc.version,
                json.readValue(doc.details,new TypeReference<Map<String,String>>() {}),
                amount>0 && layout.amountLabel()!=null && d.field(code,"update",doc.subject,doc.org)==2,
                export?List.of():allowed));
        }
        return result;
    }

    @GetMapping("/documents/{code}")
    Map<String,Object> records(Authentication auth,HttpSession session,@PathVariable String code,@RequestParam int tenant) {
        Decision d=authorize(auth,session,tenant,code,"read");
        var template=layout(code,"read");
        Map<String,Integer> operations=new LinkedHashMap<>();
        int read=d.field(code,"read",d.subject(),d.org());
        for (var action:List.of("create","import")) {
            int field=d.field(code,action,d.subject(),d.org());
            if(template.supports(action) && field>=0 && read>=0) {
                operations.put(action,read==0 || template.amountLabel()==null ? 0 : field);
            }
        }
        if(d.rules().containsKey(code+":export")) operations.put("export",0);
        return Map.of("rows",list(d,code,template,false),"operations",operations,"revision",d.revision(),"template",template);
    }

    @GetMapping("/documents/{code}/export")
    List<Row> export(Authentication auth,HttpSession session,@PathVariable String code,@RequestParam int tenant) {
        return list(authorize(auth,session,tenant,code,"export"),code,layout(code,"export"),true);
    }

    private static boolean available(BusinessLayout layout,Doc doc,String action) {
        if (!layout.supports(action)) return false;
        if (!layout.workflow()) return true;
        return "OPEN".equals(doc.status) || ("REJECTED".equals(doc.status) && Set.of("update","delete").contains(action));
    }

    private String validate(BusinessLayout layout,Input data) {
        if (data==null || data.title==null || data.title.isBlank() || data.title.length()>120 ||
                (data.amount!=null && (layout.amountLabel()==null || data.amount.signum()<0 || data.amount.scale()>2 || data.amount.precision()>15))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"请核对名称及金额字段。");
        }
        return json.writeValueAsString(layout.validate(data.details));
    }

    @PostMapping("/documents/{code}")
    void create(Authentication auth,HttpSession session,@PathVariable String code,@RequestParam int tenant,
                @RequestBody Input data) {
        insert(authorize(auth,session,tenant,code,"create"),layout(code,"create"),code,"create",data);
    }

    @PostMapping("/documents/{code}/import")
    @Transactional
    void batch(Authentication auth,HttpSession session,@PathVariable String code,@RequestParam int tenant,
               @RequestBody List<Input> rows) {
        var d=authorize(auth,session,tenant,code,"import");
        if(rows.isEmpty() || rows.size()>200) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"每次导入 1 到 200 条。");
        var template=layout(code,"import");
        for (var row:rows) insert(d,template,code,"import",row);
    }

    private void insert(Decision d,BusinessLayout layout,String code,String action,Input data) {
        String details=validate(layout,data);
        int field=d.field(code,action,d.subject(),d.org());
        int read=d.field(code,"read",d.subject(),d.org());
        if (field<0 || read<0 || (data.amount!=null && (field<2 || read==0))) throw denied();
        db.sql("insert into document(tenant,org,resource,subject,author,title,amount,details) values(?,?,?,?,?,?,?,cast(? as jsonb))")
            .params(d.tenant(),d.org(),code,d.subject(),d.name(),data.title.strip(),data.amount==null ? BigDecimal.ZERO:data.amount,details).update();
    }

    @PutMapping("/documents/{code}/{id}")
    void edit(Authentication auth,HttpSession session,@PathVariable String code,@PathVariable long id,
              @RequestParam int tenant,@RequestParam int version,@RequestBody Input input) {
        modify(authorize(auth,session,tenant,code,"update"),code,id,version,"update",input);
    }

    @DeleteMapping("/documents/{code}/{id}")
    void delete(Authentication auth,HttpSession session,@PathVariable String code,@PathVariable long id,
                @RequestParam int tenant,@RequestParam int version) {
        modify(authorize(auth,session,tenant,code,"delete"),code,id,version,"delete",null);
    }

    @PostMapping("/documents/{code}/{id}/{action:approve|reject}")
    void approve(Authentication auth,HttpSession session,@PathVariable String code,@PathVariable long id,
                 @PathVariable String action,@RequestParam int tenant,@RequestParam int version) {
        modify(authorize(auth,session,tenant,code,action),code,id,version,action,null);
    }

    private void modify(Decision d,String code,long id,int version,String action,Input data) {
        var layout=layout(code,action);
        var doc=db.sql("""
            select id,org,subject,author,title,amount,status,reviewer,version,cast(details as text) as details from document
            where tenant=? and resource=? and id=?
            """).params(d.tenant(),code,id).query(Doc.class).optional().orElseThrow(Documents::denied);
        int field=d.field(code,action,doc.subject,doc.org);
        int read=d.field(code,"read",doc.subject,doc.org);
        if (read<0 || field<0 || (data!=null && data.amount!=null && (field<2 || read==0))) throw denied();
        if (!available(layout,doc,action) || doc.version!=version) throw stale();
        String where=" where tenant=:tenant and resource=:code and id=:id and version=:version";
        var change=switch(action) {
            case "delete" -> db.sql("delete from document"+where);
            case "update" -> db.sql("update document set title=:title,details=cast(:details as jsonb),amount=:money,"+
                "status=case when :workflow then 'OPEN' else status end,reviewer=case when :workflow then null else reviewer end,"+
                "version=version+1,updated_at=now()"+where)
                .param("details",validate(layout,data)).param("workflow",layout.workflow())
                .param("title",data.title.strip()).param("money",data.amount==null?doc.amount:data.amount);
            case "approve","reject" -> db.sql("update document set status=:status,reviewer=:actor,version=version+1,updated_at=now()"+where)
                .param("status",action.equals("approve")?"APPROVED":"REJECTED").param("actor",d.name());
            default -> throw denied();
        };
        if(change.param("tenant",d.tenant()).param("code",code).param("id",id).param("version",version).update()!=1) throw stale();
    }

    private static ResponseStatusException stale(){
        return new ResponseStatusException(HttpStatus.CONFLICT,"记录已变化，请刷新页面后核对。");
    }
    private static ResponseStatusException denied(){
        return new ResponseStatusException(HttpStatus.FORBIDDEN,"当前账号没有该数据或字段的操作权限。");
    }
}
