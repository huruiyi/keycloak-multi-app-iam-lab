'use strict'
let current, resource, data, term='', state='', page=0, navTerm='', loading=false
const statuses={OPEN:'待审核',APPROVED:'已通过',REJECTED:'已驳回'}
const orgName=id=>current.departments.find(d=>d.id===id)?.name
const docUrl=(path='',item)=>`/api/documents/${resource.code}${path}?tenant=${current.tenant}`+(item?'&version='+item.version:'')
const number=new Intl.NumberFormat('zh-CN',{style:'currency',currency:'CNY'})
const moduleIcons={
    office:'wallet', supplies:'box', seal:'stamp', visitor:'people', hr:'people', attendance:'clock',
    meeting:'calendar', travel:'case', document:'file', archive:'folder', train:'book', vehicle:'truck', facility:'tune',
    purchase:'cart', sourcing:'compare', payables:'wallet', stock:'box', warehouse:'warehouse', sales:'cart',
    finance:'wallet', production:'tune', quality:'checklist', supplier:'company', contract:'file', asset:'box',
    logistics:'truck', plan:'calendar', project:'case', cost:'wallet', budget:'wallet', equipment:'tune',
    retail:'cart', settle:'wallet', customer:'people', service:'checklist', data:'tree'
}
function nav(){
    const term=navTerm.trim().toLowerCase()
    const items=current.menus.filter(m=>[m.name,m.module,m.folder,m.code].some(value=>value.toLowerCase().includes(term)))
    const groups=Map.groupBy(items,m=>m.moduleCode)
    const tree=$('#businessNav')
    tree.innerHTML=Array.from(groups,([code,menus])=>{
        const active=resource?.moduleCode===code
        const folders=Map.groupBy(menus,m=>m.folder)
        const expanded=active?resource.folder:menus[0].folder
        return `<details class="module" ${term?'open':'name="business-module"'} ${active&&!term?'open':''}>
            <summary>${icon(moduleIcons[code]||'folder')}<span>${e(menus[0].module)}</span><span class="count">${menus.length}</span>${icon('arrow')}</summary>`+
            Array.from(folders,([folder,list])=>
                `<details class="branch" ${term||folder===expanded?'open':''}>
                    <summary>${e(folder)}${icon('arrow')}</summary>`+
                list.map(m=>btn('doc|'+m.code,e(m.name),'',m.code===resource?.code?'active':'')).join('')+
                '</details>').join('')+'</details>'
    }).join('')||empty('暂无匹配菜单')
    tree.scrollTop=0
    const selected=$('button.active',tree)
    if(selected){
        selected.setAttribute('aria-current','page')
        if(!term){
            const bottom=selected.getBoundingClientRect().bottom-tree.getBoundingClientRect().bottom
            if(bottom>0)tree.scrollTop+=bottom+8
        }
    }

}
function header(){
    $('#selectors').innerHTML=`<label>${icon('company')}<select id="tenant" aria-label="当前租户">${opts(current.tenants,current.tenant)}</select></label>`
    $('#tenant').onchange=event=>load(+event.target.value)
    $('#nav').innerHTML=searchBox('findMenu','查找业务菜单',navTerm)+'<div id="businessNav"></div>'
    $('#findMenu').oninput=event=>{navTerm=event.target.value;nav()}
    nav()
    const trail=resource?[resource.module,resource.folder,resource.name]:[]
    $('#crumb').innerHTML=icon('company')+'<span>'+app.toUpperCase()+'</span>'+trail.map((part,i)=>
        icon('arrow')+(i===trail.length-1?'<b>'+e(part)+'</b>':'<span>'+e(part)+'</span>')).join('')
}
async function load(tenant,code){
    if(loading)return
    loading=true
    workspace.setAttribute('aria-busy','true')
    try{
        current=tenant?await api('/api/tenant?tenant='+tenant,{}):await api('/api/me')
        resource=current.menus.find(m=>m.code===(code||resource?.code))||current.menus[0]
        header()
        if(!resource){
            workspace.innerHTML=empty('当前租户没有可用的菜单，请联系管理员分配角色或切换租户。')+btn('reload','重新加载','reset')
            return
        }
        data=await api(docUrl())
        if(data.revision!==current.revision)throw Error('授权配置刚刚更新，请重新加载。')
        workspace.innerHTML=`<div class="headline"><div><h1>${e(resource.name)}</h1><span class="version">V${data.revision}</span></div>
            <div>${btn('explain','我的权限','key')}${btn('reload','刷新','reset')}${data.operations.create!=null?btn('create','新增'+e(resource.name),'plus','primary'):''}</div></div>
            <section class="panel context"><span class="avatar">${e(current.name.slice(0,1))}</span><strong>${e(current.name)}</strong>
            <span>${e(orgName(current.org))}</span><span class="sep">/</span>
            ${current.roles.map(name=>`<span class="tag">${e(name)}</span>`).join('')}<div class="grow"></div>
            <code>${e(resource.code)}</code></section>
            <section class="panel"><div id="tools">${searchBox('findDocs','搜索'+e(data.template.titleLabel)+'、编号、创建人',term)}
            <select aria-label="单据状态" id="status">${opt('','全部状态',state)+Object.entries(statuses).map(([k,v])=>opt(k,v,state)).join('')}</select>
            <div class="grow"></div>${'import' in data.operations?btn('import','导入'):''}${'export' in data.operations?btn('export','导出','export'):''}</div>
            <div id="docs"></div></section>`
        $('#findDocs').oninput=ev=>{term=ev.target.value;page=0;table()}
        $('#status').onchange=ev=>{state=ev.target.value;page=0;table()}
        table()
    }catch(err){showFailure(err)}finally{loading=false;workspace.removeAttribute('aria-busy')}
}
function table(){
    const {titleLabel,amountLabel}=data.template
    // 无金额的表单也保留以往录入的非零金额，金额权限仍由服务端决定。
    const money=amountLabel||data.rows.some(d=>d.amount!=null&&d.amount!==0)
    const rows=data.rows.filter(d=>(!state||d.status===state)&&('#'+d.id+d.title+d.author).toLowerCase().includes(term.trim().toLowerCase()))
    const pages=Math.max(1,Math.ceil(rows.length/12))
    page=Math.max(0,Math.min(pages-1,page))
    $('#docs').innerHTML=(!rows.length?empty('当前范围内没有单据。'):`<table><thead><tr><th>编号</th><th>${e(titleLabel)}</th><th>所属部门</th><th>创建人</th>
        ${money?`<th>${e(amountLabel||'金额')}</th>`:''}<th>状态</th><th>审核人</th><th>操作</th></tr></thead><tbody>`+rows.slice(page*12,page*12+12).map(d=>
        `<tr><td>#${d.id}</td><td><strong>${e(d.title)}</strong></td><td>${e(orgName(d.org))}</td><td>${e(d.author)}</td>
        ${money?`<td>${d.amount==null?'••••':number.format(d.amount)}</td>`:''}<td><span class="tag ${d.status}">${statuses[d.status]}</span></td>
        <td>${e(d.reviewer||'—')}</td><td>${d.actions.map(a=>btn(a+'|'+d.id,actionNames[a],'',a==='delete'?'text danger':'text')).join('')||
            (d.status==='APPROVED'?'已完成':'仅可查看')}</td></tr>`).join('')+'</tbody></table>')+
        `<div class="pager">共 ${rows.length} 条<div class="grow"></div><button data-cmd="prev" ${!page?'disabled':''}>上一页</button>
        ${page+1} / ${pages}<button data-cmd="next" ${page+1===pages?'disabled':''}>下一页</button></div>`
}
function explain(){
    modal(resource.name+' · 我的权限',`<p>${e(current.name)} / ${e(current.tenants.find(t=>t.id===current.tenant).name)} / ${e(orgName(current.org))}</p>
        <table><thead><tr><th>操作</th><th>来源</th><th>数据范围</th>${data.template.amountLabel?'<th>金额</th>':''}</tr></thead>
        <tbody>${Object.entries(actionNames).map(([code,label])=>{
            const rules=current.rules[resource.code+':'+code]||[]
            return rules.length?rules.map(r=>`<tr><td>${label}</td><td>${e(r.source)}</td><td>${e(r.customOrg?orgName(r.customOrg):scopeName(r.scope))}</td>
            ${data.template.amountLabel?`<td>${fieldModes[r.amount]}</td>`:''}</tr>`).join(''):`<tr><td>${label}</td><td colspan="${data.template.amountLabel?3:2}">未授权</td></tr>`
        }).join('')}</tbody></table><p>同一操作的多个授权按并集合并。单据还须满足查看范围和状态条件。</p>`,null,'',true)
}
async function submit(path,body,method,doc){
    await api(docUrl(path,doc),body,method)
    toast('操作已完成')
    await load()
}
function edit(doc){
    const {titleLabel,amountLabel,example}=data.template
    const canEdit=amountLabel&&(doc?doc.editAmount:data.operations.create===2)
    modal((doc?'编辑':'新增')+e(resource.name),`<p>${e(resource.module)} / ${e(orgName(doc?.org||current.org))}</p>
        <label>${e(titleLabel)}<input name="title" placeholder="${e(example)}" maxlength="120" required value="${e(doc?.title)}"></label>
        ${canEdit?`<label>${e(amountLabel)}（元）<input required type="number" min="0" step="0.01" name="amount" value="${doc?.amount??0}"></label>`:''}
        ${doc?.status==='REJECTED'?'<p>保存后将重新提交审核。</p>':''}`,v=>submit(doc?'/'+doc.id:'',
            {title:v.title,amount:canEdit?Number(v.amount):null},doc?'PUT':'POST',doc),'保存')
}
commands(document,async cmd=>{
    const [op,id]=cmd.split('|')
    if(op==='reload')return load()
    if(op==='doc'){page=0;navTerm=term=state='';return load(null,id)}
    if(op==='prev'||op==='next'){page+=op==='next'?1:-1;return table()}
    if(op==='explain')return explain()
    if(op==='create')return edit()
    if(op==='export')return download(resource.code.replace(':','-'),await api(docUrl('/export')))
    if(op==='import'){
        const {titleLabel,amountLabel,example}=data.template
        const amount=amountLabel&&data.operations.import===2
        return modal('导入'+e(resource.name),`<p>每行填写${e(titleLabel)}${amount?'和'+e(amountLabel)+'，以英文逗号分隔':''}，最多 200 条。</p>
            <label>单据内容<textarea name="rows" required rows="6" placeholder="${e(example||resource.name)}${amount?',1500':''}"></textarea></label>`,
            v=>submit('/import',v.rows.trim().split(/\r?\n/).map(line=>{
                const values=line.split(',')
                if(values.length!==(amount?2:1)||(amount&&(!values[1].trim()||!Number.isFinite(+values[1]))))throw Error('请核对每行的格式。')
                return {title:values[0],amount:amount?+values[1]:null}
            }),'POST'),'确认导入')
    }
    const doc=data?.rows.find(d=>d.id===+id)
    if(!doc)return
    if(op==='update')return edit(doc)
    const title=op==='approve'?'通过审核':actionNames[op]
    modal(title,`<p>确定对 #${doc.id} ${e(doc.title)} 执行「${title}」吗？</p>`,
        ()=>submit('/'+doc.id+(op==='delete'?'':'/'+op),undefined,op==='delete'?'DELETE':'POST',doc),title)
})
load()
