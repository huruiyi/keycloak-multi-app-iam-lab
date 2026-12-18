<#macro content>
    <#-- 沿用 Keycloak 的表单、会话检查和密码显隐逻辑，只在扩展点添加品牌与演示入口。 -->
    <aside class="showcase" aria-label="单点登录">
        <img src="${url.resourcesPath}/img/identity.svg" alt="" width="680" height="480">
        <h2>一次登录，访问多个应用</h2>
        <ul><li>ERP 业务平台</li><li>OA 协同办公</li><li>统一权限中心</li></ul>
    </aside>
    <#assign apps = {"erp":"ERP 业务平台", "oa":"OA 协同办公", "center":"统一权限中心"}>
    <#assign app = (client.clientId)!''>
    <#if pageId == "login" && apps[app]??>
        <p class="destination">使用企业账号登录 <strong>${apps[app]}</strong></p>
        <#if realm.name == "demo" && !usernameHidden??>
            <section class="examples" aria-label="演示账号">
                <div><strong>演示账号</strong><span>初始密码与账号相同</span></div>
                <div class="accounts">
                    <#if app != "center">
                        <button type="button">zhangsan</button>
                        <button type="button">lisi</button>
                    </#if>
                    <button type="button">iam-admin</button>
                </div>
            </section>
            <script type="module" src="${url.resourcesPath}/js/examples.js"></script>
        </#if>
    </#if>
</#macro>
