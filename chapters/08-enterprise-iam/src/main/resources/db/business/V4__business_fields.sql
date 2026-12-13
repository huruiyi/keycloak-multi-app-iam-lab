-- 业务字段按稳定的菜单权限码配置。金额始终走 document.amount 的独立授权。
alter table document add column details jsonb not null default '{}';
alter table document_template add column kind text not null default 'workflow'
    check (kind in ('workflow','register','report'));
alter table document_template add column fields jsonb not null default '[]';

-- choices 为枚举选项或演示值。日期以天为偏移量，数值以首个值为基准。
create temporary table field_spec (
    key text primary key, label text not null, type text not null, choices text[] not null
) on commit drop;
insert into field_spec values
    ('supplier', '供应商', 'text', '{锐达机电,恒信工业,晨光五金,海源科技,宏远机械}'),
    ('customer', '客户', 'text', '{嘉禾电子,瑞丰制造,联创智能,鼎盛科技}'),
    ('buyer', '采购员', 'text', '{周宁,刘畅,孙悦,吴桐}'),
    ('owner', '负责人', 'text', '{王晨,陈林,方远,周宁}'),
    ('contact', '联系人', 'text', '{郑敏,孙悦,李浩,林帆}'),
    ('area', '区域', 'choice', '{华东,华北,华南,西南}'),
    ('phone', '联系电话', 'text', '{021-55580102,010-55580203,0755-55580304}'),
    ('grade', '合作等级', 'choice', '{战略,核心,普通,观察}'),
    ('industry', '行业', 'choice', '{电子信息,装备制造,汽车零部件,现代物流}'),
    ('valid', '档案状态', 'choice', '{启用,停用}'),
    ('category', '类别', 'choice', '{常规,专项,临时}'),
    ('priority', '优先级', 'choice', '{普通,加急,紧急}'),
    ('versionNo', '版本', 'text', '{V1.1,V2.0,V2.3,V3.0}'),
    ('contractNo', '合同编号', 'text', '{HT}'),
    ('orderNo', '订单号', 'text', '{PO}'),
    ('sku', '物料编码', 'text', '{MAT}'),
    ('batch', '批次号', 'text', '{LOT}'),
    ('warehouse', '仓库', 'text', '{中心仓,华东仓,备件仓,周转仓}'),
    ('destination', '调入仓', 'text', '{华南仓,苏州仓,杭州仓,北区仓}'),
    ('bin', '库位', 'text', '{A-03-02,B-12-04,C-01-01,A-08-05}'),
    ('zone', '库区', 'choice', '{收货区,拣选区,高位区,周转区}'),
    ('unit', '单位', 'choice', '{件,套,箱,个,台,卷,条,盒,组,米,双,包,把,块,吨,支,副,本,批}'),
    ('qty', '数量', 'integer', '{60}'),
    ('book', '账面数量', 'integer', '{90}'),
    ('actual', '实盘数量', 'integer', '{85}'),
    ('available', '可用库存', 'integer', '{180}'),
    ('locked', '冻结库存', 'integer', '{12}'),
    ('minimum', '库存下限', 'integer', '{35}'),
    ('days', '天数', 'integer', '{7}'),
    ('age', '库龄（天）', 'integer', '{120}'),
    ('count', '笔数', 'integer', '{25}'),
    ('volume', '业务量', 'integer', '{158}'),
    ('percent', '完成率（%）', 'percent', '{85}'),
    ('rate', '占比（%）', 'percent', '{70}'),
    ('date', '业务日期', 'date', '{0}'),
    ('incurred', '费用日期', 'date', '{0}'),
    ('origin', '调出仓', 'text', '{华东仓,中转仓,中心仓,成品仓}'),
    ('receiverDept', '领用部门', 'text', '{技术部,财务部,市场部,行政部}'),
    ('apply', '申请日期', 'date', '{0}'),
    ('due', '到期日', 'date', '{90}'),
    ('delivery', '交货日期', 'date', '{12}'),
    ('arrived', '到货日期', 'date', '{0}'),
    ('signed', '签订日期', 'date', '{-60}'),
    ('start', '开始日期', 'date', '{0}'),
    ('end', '结束日期', 'date', '{5}'),
    ('period', '统计月份', 'month', '{0}'),
    ('year', '年度', 'integer', '{2026}'),
    ('deadline', '截止日期', 'date', '{10}'),
    ('plan', '计划日期', 'date', '{5}'),
    ('effective', '生效日期', 'date', '{-10}'),
    ('reviewDate', '复核日期', 'date', '{0}'),
    ('reason', '原因', 'text', '{规格调整,到货延期,计划变更,质量复检,规格不符,到货破损,搬运破损,浸水报损,来料待检,包装受潮}'),
    ('method', '采购方式', 'choice', '{公开招标,竞争性谈判,询价采购,单一来源}'),
    ('payment', '结算方式', 'choice', '{月结,现结,分期,预付}'),
    ('invoice', '发票号码', 'text', '{FP}'),
    ('invoiceType', '发票类型', 'choice', '{增值税专票,增值税普票,电子发票}'),
    ('bank', '开户行', 'text', '{工商银行,建设银行,招商银行,农业银行}'),
    ('account', '科目', 'text', '{银行存款,应收账款,应付账款,管理费用}'),
    ('direction', '收支方向', 'choice', '{收入,支出}'),
    ('voucher', '凭证字号', 'text', '{记}'),
    ('costCenter', '成本中心', 'text', '{运营中心,技术中心,销售中心,制造中心}'),
    ('channel', '销售渠道', 'choice', '{直销,经销,电商}'),
    ('rep', '客户经理', 'text', '{赵欣,刘畅,许晴}'),
    ('salesCount', '成交单数', 'integer', '{33}'),
    ('line', '生产线', 'text', '{总装一线,机加二线,试制线,包装三线}'),
    ('process', '工序', 'text', '{装配,焊接,机加,测试}'),
    ('team', '班组', 'text', '{装配一组,检测二组,机加三组,维修一组}'),
    ('planned', '计划数量', 'integer', '{220}'),
    ('finished', '完成数量', 'integer', '{150}'),
    ('hours', '工时（小时）', 'integer', '{24}'),
    ('inspector', '检验员', 'text', '{周宁,方远,刘畅}'),
    ('checks', '抽检数', 'integer', '{80}'),
    ('defects', '不合格数', 'integer', '{3}'),
    ('result', '检验结论', 'choice', '{合格,复检,不合格}'),
    ('quality', '合格率（%）', 'percent', '{96}'),
    ('issue', '问题类型', 'choice', '{尺寸偏差,包装破损,外观瑕疵,装配异常}'),
    ('counterparty', '签约方', 'text', '{明远物业,裕华实业,瑞丰制造,联创智能}'),
    ('legal', '经办人', 'text', '{周宁,方远,孙悦}'),
    ('assetNo', '资产编号', 'text', '{ZC}'),
    ('deviceNo', '设备编号', 'text', '{EQ}'),
    ('model', '规格型号', 'text', '{MX-420,QL-210,T-880D,KX-900}'),
    ('place', '存放地点', 'text', '{研发楼2层,生产车间,总部1层,东区仓库}'),
    ('custodian', '保管人', 'text', '{周宁,孙悦,赵欣}'),
    ('assetState', '使用状态', 'choice', '{在用,闲置,维修中}'),
    ('condition', '运行状态', 'choice', '{正常,检修中,停机}'),
    ('carrier', '承运商', 'text', '{安达物流,中运快线,德信运输,海川物流}'),
    ('plate', '车牌号', 'text', '{沪A·30516,苏E·28791,浙A·63108,粤B·92086}'),
    ('driver', '驾驶员', 'text', '{张海,李明,周杰,方远}'),
    ('waybill', '运单号', 'text', '{YD}'),
    ('weight', '重量（kg）', 'integer', '{580}'),
    ('distance', '里程（km）', 'integer', '{260}'),
    ('arrival', '预计送达', 'date', '{3}'),
    ('project', '项目经理', 'text', '{许晴,陈林,赵欣}'),
    ('phase', '项目阶段', 'choice', '{立项,设计,实施,验收}'),
    ('milestone', '里程碑', 'text', '{需求冻结,方案评审,联调完成,正式上线}'),
    ('risk', '风险等级', 'choice', '{低,中,高}'),
    ('budgetCategory', '预算科目', 'text', '{设备采购,运营支出,人员培训,市场推广}'),
    ('usage', '使用率（%）', 'percent', '{61}'),
    ('member', '会员号', 'text', '{VIP}'),
    ('payType', '支付方式', 'choice', '{微信,支付宝,银行卡,现金}'),
    ('clerk', '收银员', 'text', '{郑敏,林帆,孙悦}'),
    ('ticket', '工单号', 'text', '{WO}'),
    ('engineer', '工程师', 'text', '{方远,周宁,陈林}'),
    ('serviceType', '服务方式', 'choice', '{远程,上门,返厂}'),
    ('score', '满意度（%）', 'percent', '{90}'),
    ('source', '来源系统', 'choice', '{ERP,OA,WMS,CRM}'),
    ('sync', '同步状态', 'choice', '{已同步,同步中,异常}'),
    ('errors', '异常数', 'integer', '{3}'),
    ('total', '总数', 'integer', '{113}'),
    ('idCode', '编码', 'text', '{BM}'),
    ('recordState', '处理进度', 'choice', '{待处理,处理中,已完成}'),
    ('expense', '费用类别', 'choice', '{差旅费,办公费,会议费,培训费,交通费,服务费}'),
    ('bills', '票据张数', 'integer', '{4}'),
    ('borrowNo', '借款编号', 'text', '{JK}'),
    ('repay', '预计还款日', 'date', '{28}'),
    ('payee', '收款单位', 'text', '{天海通信,明远物业,启程办公,嘉禾电子}'),
    ('purpose', '用途', 'text', '{部门培训,日常办公,项目交付,现场支持}'),
    ('receiver', '领用人', 'text', '{陈林,周宁,林帆,郑敏}'),
    ('seal', '印章类型', 'choice', '{公章,合同章,财务章,人事章,合同专用章,财务专用章}'),
    ('copies', '份数', 'integer', '{3}'),
    ('returnDate', '归还日期', 'date', '{3}'),
    ('company', '来访单位', 'text', '{宏远科技,鼎立工业,华光实业}'),
    ('host', '被访人', 'text', '{李明,孙悦,周宁,陈林}'),
    ('visitPurpose', '来访事由', 'text', '{现场调研,合同洽谈,项目验收}'),
    ('visitTime', '来访时间', 'datetime-local', '{0}'),
    ('leaveTime', '离开时间', 'datetime-local', '{1}'),
    ('visitors', '来访人数', 'integer', '{3}'),
    ('pass', '通行证号', 'text', '{TK}'),
    ('visitState', '来访状态', 'choice', '{已预约,已到访,已签离}'),
    ('staffNo', '工号', 'text', '{EMP}'),
    ('position', '岗位', 'text', '{财务专员,产品经理,质量工程师,客户经理}'),
    ('hire', '入职日期', 'date', '{-365}'),
    ('employment', '在职状态', 'choice', '{在职,试用,离职}'),
    ('labor', '用工性质', 'choice', '{全职,实习,兼职}'),
    ('newDept', '调入部门', 'text', '{技术中心,业务拓展部,采购部,人事部}'),
    ('employee', '员工', 'text', '{孙悦,林帆,刘畅,周宁}'),
    ('department', '部门', 'text', '{研发部,行政部,采购部,财务部}'),
    ('leaveType', '假别', 'choice', '{年假,事假,病假,调休}'),
    ('fromTime', '开始时间', 'datetime-local', '{0}'),
    ('toTime', '结束时间', 'datetime-local', '{1}'),
    ('shift', '班次', 'choice', '{早班,中班,晚班,常白班}'),
    ('actualDays', '出勤天数', 'integer', '{18}'),
    ('late', '迟到次数', 'integer', '{2}'),
    ('attendTime', '打卡时间', 'datetime-local', '{0}'),
    ('location', '地点', 'text', '{总部大厅,南区前台,东门岗亭,研发中心}'),
    ('room', '会议室', 'text', '{远山厅301,海岳厅206,北辰厅502,云帆厅108}'),
    ('seats', '容纳人数', 'integer', '{32}'),
    ('organizer', '组织人', 'text', '{周宁,陈林,赵欣}'),
    ('participants', '参会人数', 'integer', '{12}'),
    ('meetingState', '会议状态', 'choice', '{已预约,进行中,已结束,已取消}'),
    ('meetingType', '会议类型', 'choice', '{例会,评审会,培训,研讨会}'),
    ('city', '目的地', 'text', '{上海,苏州,杭州,深圳,成都}'),
    ('transport', '交通方式', 'choice', '{高铁,飞机,公务车,长途汽车}'),
    ('traveller', '出差人', 'text', '{赵欣,孙悦,方远,陈林}'),
    ('fileNo', '文号', 'text', '{行发}'),
    ('secrecy', '密级', 'choice', '{公开,内部,保密}'),
    ('office', '发文部门', 'text', '{总经理办公室,财务部,行政部,人力资源部}'),
    ('archives', '档号', 'text', '{DA}'),
    ('retention', '保管期限', 'choice', '{10年,30年,永久}'),
    ('shelf', '存放位置', 'text', '{A区3层,B区2层,C区5层}'),
    ('borrower', '借阅人', 'text', '{何川,周宁,刘畅,林帆}'),
    ('teacher', '讲师', 'text', '{林老师,方老师,陈老师}'),
    ('credits', '学分', 'integer', '{4}'),
    ('trainees', '参训人数', 'integer', '{35}'),
    ('classroom', '培训地点', 'text', '{线上课堂,总部培训室,研发楼报告厅}'),
    ('vehicleType', '车型', 'choice', '{商务车,轿车,客车,货车}'),
    ('route', '行车路线', 'text', '{总部至机场,南区至总部,研发楼至车站,总部至园区}'),
    ('building', '楼栋', 'text', '{A座,B座,C座,D座}'),
    ('repairState', '工单状态', 'choice', '{待派单,处理中,已完工}'),
    ('inQty', '入库数量', 'integer', '{110}'),
    ('outQty', '出库数量', 'integer', '{70}'),
    ('turnover', '周转次数', 'integer', '{8}'),
    ('terms', '账期（天）', 'integer', '{30}'),
    ('mode', '运输方式', 'choice', '{公路,铁路,航空,水运}'),
    ('recipient', '收货人', 'text', '{张海,林帆,刘畅,周宁}'),
    ('balance', '假期余额（天）', 'integer', '{8}'),
    ('minutes', '时长（分钟）', 'integer', '{60}'),
    ('passRate', '达标率（%）', 'percent', '{90}'),
    ('duration', '时长（小时）', 'integer', '{8}'),
    ('serial', '序列号', 'text', '{SN}'),
    ('priceDate', '报价日期', 'date', '{0}'),
    ('product', '商品名称', 'text', '{显示器,读卡器,无线耳机,智能手环}'),
    ('tender', '招标编号', 'text', '{ZB}'),
    ('quotes', '报价家数', 'integer', '{5}'),
    ('receive', '签收日期', 'date', '{0}'),
    ('deliveryState', '交付状态', 'choice', '{未发货,部分交付,已交付}'),
    ('tax', '税率', 'choice', '{13%,9%,6%,3%}'),
    ('size', '人数', 'integer', '{26}'),
    ('routeState', '运输状态', 'choice', '{待发运,运输中,已签收}'),
    ('unitType', '物料类别', 'choice', '{原料,半成品,成品,备件}'),
    ('effect', '执行情况', 'choice', '{未开始,执行中,已完成}'),
    ('desk', '工位号', 'text', '{GX}'),
    ('floors', '楼层', 'text', '{1层,2层,3层,5层}'),
    ('publisher', '发布人', 'text', '{孙悦,刘畅,方远}'),
    ('redeem', '积分', 'integer', '{300}'),
    ('resolve', '问题处理', 'choice', '{跟进中,已解决,已关闭}');

create temporary table list_spec (
    resource text primary key, kind text, title_label text, amount_label text, keys text[]
) on commit drop;
insert into list_spec
select code,kind,title_label,amount_label,string_to_array(fields,' ')
from (values
    -- purchase
    ('purchase:order', 'workflow', '采购物料', '订单金额', 'supplier qty unit delivery'),
    ('purchase:change', 'workflow', '变更事项', '变更后金额', 'orderNo supplier reason apply'),
    ('purchase:review', 'workflow', '采购项目', '采购金额', 'orderNo supplier apply'),
    ('purchase:verify purchase:transfer purchase:cancel', 'register', '采购物料', null, 'orderNo supplier delivery deliveryState'),
    ('purchase:request', 'workflow', '需求物料', '预算金额', 'qty unit plan priority'),
    ('purchase:plan', 'workflow', '计划物料', '计划金额', 'qty unit period method'),
    ('purchase:type purchase:group', 'register', '需求物料', null, 'qty unit deadline priority'),
    ('purchase:category', 'register', '请购类型', null, 'idCode method effective valid'),
    ('purchase:execute', 'workflow', '入库物料', '入库金额', 'supplier warehouse qty unit arrived'),
    ('purchase:return', 'workflow', '退货物料', '退货金额', 'supplier qty unit reason'),
    ('purchase:sign', 'register', '到货物料', null, 'orderNo recipient qty receive'),
    ('purchase:exception purchase:visit', 'register', '物料名称', null, 'supplier planned actual reason'),
    ('purchase:contract', 'workflow', '合同标的', '合同金额', 'contractNo supplier signed due'),
    ('purchase:owner', 'register', '负责品类', null, 'buyer supplier area'),
    ('purchase:archive', 'register', '合同标的', '合同金额', 'contractNo supplier signed shelf'),
    ('purchase:progress', 'report', '合同标的', '合同金额', 'contractNo supplier due percent'),
    -- sourcing
    ('purchase:quote', 'workflow', '询价标的', '目标金额', 'supplier qty unit deadline'),
    ('purchase:partner purchase:template purchase:tag', 'register', '询价标的', '报价', 'supplier priceDate deadline tax'),
    ('purchase:dictionary', 'register', '物料名称', '协议价', 'sku supplier unit effective'),
    ('purchase:daily', 'register', '招标项目', '预算金额', 'tender method deadline'),
    ('purchase:monthly purchase:detail purchase:summary', 'register', '项目名称', '投标金额', 'tender supplier date quotes'),
    -- payables
    ('purchase:reconcile', 'workflow', '对账事项', '对账金额', 'supplier period count'),
    ('purchase:payment', 'workflow', '付款事由', '付款金额', 'supplier invoice payment plan'),
    ('purchase:trend', 'register', '发票摘要', '价税合计', 'supplier invoice invoiceType tax'),
    ('purchase:quarter', 'report', '应付项目', '未付金额', 'supplier due days'),
    ('purchase:annual', 'report', '付款项目', '计划金额', 'supplier plan percent'),
    -- stock
    ('stock:execute', 'workflow', '盘点物料', null, 'warehouse bin book actual'),
    ('stock:return', 'workflow', '调拨物料', null, 'origin destination qty unit date'),
    ('stock:quote', 'workflow', '调整物料', null, 'warehouse book actual reason'),
    ('stock:contract stock:reconcile', 'workflow', '物料名称', null, 'warehouse batch qty reason'),
    ('stock:payment', 'workflow', '报损物料', '损失金额', 'warehouse qty unit reason'),
    ('stock:plan', 'register', '物料名称', null, 'warehouse minimum available unit'),
    ('stock:change', 'register', '物料名称', null, 'warehouse batch date reason'),
    ('stock:type', 'register', '仓库名称', null, 'idCode area custodian valid'),
    ('stock:group stock:category', 'register', '货位名称', null, 'warehouse zone bin custodian'),
    ('stock:tag', 'register', '物料名称', null, 'sku batch warehouse unit'),
    ('stock:partner stock:template stock:dictionary stock:owner', 'register', '管理对象', null, 'warehouse custodian unit effective'),
    ('stock:daily', 'report', '物料名称', null, 'sku warehouse bin available locked unit'),
    ('stock:monthly stock:detail', 'report', '物料名称', null, 'warehouse period inQty outQty available'),
    ('stock:summary', 'report', '物料名称', '库存余额', 'warehouse period available unit'),
    ('stock:trend', 'report', '物料名称', null, 'warehouse batch age qty unit'),
    ('stock:progress', 'report', '物料名称', null, 'warehouse batch due qty unit'),
    ('stock:quarter', 'report', '物料名称', null, 'warehouse age available minimum'),
    ('stock:annual', 'report', '物料名称', null, 'warehouse period turnover outQty'),
    -- warehouse
    ('stock:receipt', 'workflow', '入库物料', '入库金额', 'warehouse bin qty unit arrived'),
    ('stock:request', 'workflow', '出库物料', '出库金额', 'warehouse recipient qty unit date'),
    ('stock:review', 'workflow', '检验物料', null, 'warehouse batch checks defects result'),
    ('stock:verify stock:sign', 'register', '物料名称', null, 'warehouse batch qty recipient receive'),
    ('stock:transfer', 'register', '移位物料', null, 'warehouse bin qty custodian'),
    ('stock:exception stock:cancel stock:archive', 'register', '物料名称', null, 'warehouse orderNo qty reason'),
    ('stock:visit', 'workflow', '破损物料', '索赔金额', 'carrier waybill qty reason'),
    -- office
    ('office:expense', 'workflow', '报销事由', '报销金额', 'expense incurred bills'),
    ('office:quote', 'workflow', '借款用途', '借款金额', 'apply repay payment'),
    ('office:reconcile', 'workflow', '核销事由', '核销金额', 'borrowNo date bills'),
    ('office:payment', 'workflow', '付款事由', '付款金额', 'payee bank invoice plan'),
    ('office:plan', 'workflow', '申请事由', '预算金额', 'expense start end'),
    ('office:type', 'register', '科目名称', null, 'idCode costCenter effective valid'),
    ('office:detail', 'report', '费用事项', '报销金额', 'period expense department bills'),
    ('office:summary', 'report', '费用事项', '分摊金额', 'period costCenter rate'),
    -- supplies
    ('office:request', 'workflow', '领用物品', null, 'qty unit receiver receiverDept date'),
    ('office:contract', 'workflow', '申购物品', '预计金额', 'qty unit purpose deadline'),
    ('office:change', 'register', '退还物品', null, 'qty unit receiver date'),
    ('office:sign', 'register', '用品名称', null, 'receiver qty unit receive'),
    ('office:group', 'register', '用品名称', null, 'sku unit minimum valid'),
    ('office:owner office:daily', 'report', '用品名称', null, 'warehouse available minimum unit'),
    ('office:monthly', 'report', '用品名称', null, 'period department outQty unit'),
    -- seal
    ('office:execute office:review', 'workflow', '用印文件', null, 'seal copies purpose apply'),
    ('office:verify', 'register', '用印文件', null, 'seal copies legal date'),
    ('office:transfer', 'workflow', '外借事由', null, 'seal borrower date returnDate'),
    ('office:cancel', 'register', '归还事项', null, 'seal borrower returnDate custodian'),
    ('office:category', 'register', '印章名称', null, 'idCode seal custodian place valid'),
    ('office:template office:archive', 'register', '文件名称', null, 'seal legal archives date'),
    -- visitor
    ('office:return office:partner', 'register', '访客姓名', null, 'company visitPurpose host visitTime visitState'),
    ('office:tag', 'register', '访客姓名', null, 'company pass host visitTime'),
    ('office:exception', 'register', '访客姓名', null, 'company host visitTime leaveTime'),
    ('office:dictionary', 'register', '接待对象', null, 'grade owner effective'),
    ('office:visit', 'register', '访客姓名', null, 'company host date score'),
    ('office:trend', 'report', '来访单位', null, 'period visitors count'),
    ('office:progress', 'report', '访客姓名', null, 'company visitTime host visitors'),
    -- sales
    ('sales:order', 'workflow', '销售商品', '订单金额', 'customer qty channel delivery'),
    ('sales:request sales:execute sales:return sales:quote', 'workflow', '商品名称', '报价', 'customer rep priceDate deadline'),
    ('sales:contract', 'workflow', '合同标的', '合同金额', 'customer contractNo signed due'),
    ('sales:reconcile sales:payment', 'register', '回款事项', '回款金额', 'customer period payment rep'),
    ('sales:plan sales:change', 'workflow', '商品名称', '订单金额', 'customer qty delivery deliveryState'),
    ('sales:type sales:group sales:category sales:tag sales:partner sales:template sales:dictionary sales:owner', 'register', '销售对象', null, 'channel area rep valid'),
    ('sales:review sales:verify sales:sign sales:transfer sales:exception sales:cancel sales:archive sales:visit', 'register', '交付事项', null, 'customer orderNo rep delivery deliveryState'),
    ('sales:daily sales:monthly', 'report', '业务对象', '销售额', 'period channel rep salesCount'),
    ('sales:detail sales:summary sales:trend sales:progress sales:quarter sales:annual', 'report', '销售对象', '成交金额', 'period channel salesCount rate'),
    -- finance
    ('finance:order finance:request finance:execute finance:return finance:quote finance:contract', 'workflow', '凭证摘要', '发生额', 'voucher account direction date'),
    ('finance:reconcile finance:payment finance:plan finance:change', 'workflow', '资金用途', '收付金额', 'bank payment direction date'),
    ('finance:type finance:group finance:category finance:tag finance:partner finance:template finance:dictionary finance:owner', 'register', '核算项目', null, 'idCode account effective valid'),
    ('finance:review finance:verify finance:sign finance:transfer finance:exception finance:cancel finance:archive finance:visit', 'register', '结账事项', '发生额', 'period account legal effect'),
    ('finance:daily finance:monthly finance:detail finance:summary', 'report', '摘要', '发生额', 'date voucher account direction'),
    ('finance:trend finance:progress finance:quarter finance:annual', 'report', '报表项目', '本期金额', 'period account rate'),
    -- production
    ('production:order production:request production:execute production:return production:quote production:contract', 'workflow', '产品名称', null, 'line planned process plan'),
    ('production:reconcile production:payment production:plan production:change', 'register', '调度对象', null, 'line team planned deadline'),
    ('production:type production:group production:category production:tag production:partner production:template production:dictionary production:owner', 'register', '生产资源', null, 'line team process hours'),
    ('production:review production:verify production:sign production:transfer production:exception production:cancel production:archive production:visit', 'register', '工序事项', null, 'line process team date effect'),
    ('production:daily production:monthly production:detail production:summary production:trend production:progress production:quarter production:annual', 'report', '生产对象', null, 'period line planned finished hours'),
    -- quality
    ('quality:order quality:request quality:execute quality:return quality:quote quality:contract', 'register', '检验批次', null, 'inspector date checks defects result'),
    ('quality:reconcile quality:payment quality:plan quality:change', 'register', '样品名称', null, 'batch qty inspector plan'),
    ('quality:type quality:group quality:category quality:tag quality:partner quality:template quality:dictionary quality:owner', 'register', '检验对象', null, 'idCode versionNo effective inspector'),
    ('quality:review quality:verify quality:sign quality:transfer quality:exception quality:cancel quality:archive quality:visit', 'workflow', '问题描述', null, 'issue inspector priority deadline'),
    ('quality:daily quality:monthly quality:detail quality:summary quality:trend quality:progress quality:quarter quality:annual', 'report', '检验对象', null, 'period checks defects quality'),
    -- supplier
    ('supplier:order', 'register', '供应商名称', null, 'industry contact phone grade area'),
    ('supplier:request supplier:execute supplier:return supplier:quote', 'workflow', '供应商名称', null, 'contact industry grade reviewDate'),
    ('supplier:contract', 'workflow', '供应商名称', '合同金额', 'contractNo signed due payment'),
    ('supplier:reconcile supplier:payment supplier:plan supplier:change', 'register', '供应商名称', null, 'contact bank payment terms'),
    ('supplier:type supplier:group supplier:category supplier:tag supplier:partner supplier:template supplier:dictionary supplier:owner', 'register', '供应商名称', null, 'industry grade buyer valid'),
    ('supplier:review supplier:verify supplier:sign supplier:transfer supplier:exception supplier:cancel supplier:archive supplier:visit', 'workflow', '供应商名称', null, 'grade buyer reviewDate risk'),
    ('supplier:daily supplier:monthly supplier:detail supplier:summary supplier:trend supplier:progress supplier:quarter supplier:annual', 'report', '供应商名称', null, 'period count quality passRate'),
    -- contract
    ('contract:order', 'register', '合同名称', '合同金额', 'contractNo counterparty signed due'),
    ('contract:request contract:execute contract:return contract:quote contract:contract', 'workflow', '合同名称', '合同金额', 'counterparty legal signed due'),
    ('contract:reconcile contract:payment contract:plan contract:change', 'register', '合同名称', '合同金额', 'contractNo counterparty due percent'),
    ('contract:type contract:group contract:category contract:tag contract:partner contract:template contract:dictionary contract:owner', 'register', '条款主题', null, 'category legal versionNo effective'),
    ('contract:review contract:verify contract:sign contract:transfer contract:exception contract:cancel contract:archive contract:visit', 'workflow', '合同名称', null, 'contractNo counterparty legal deadline'),
    ('contract:daily contract:monthly contract:detail contract:summary contract:trend contract:progress contract:quarter contract:annual', 'report', '合同名称', '合同金额', 'counterparty due percent risk'),
    -- asset
    ('asset:order', 'register', '资产名称', '资产原值', 'assetNo model custodian place assetState'),
    ('asset:request asset:execute asset:return asset:quote asset:contract', 'workflow', '资产名称', '购置金额', 'supplier model qty date'),
    ('asset:reconcile asset:payment asset:plan asset:change', 'workflow', '资产名称', null, 'assetNo custodian place date'),
    ('asset:type asset:group asset:category asset:tag asset:partner asset:template asset:dictionary asset:owner', 'register', '资产名称', null, 'assetNo model place custodian'),
    ('asset:review asset:verify asset:sign asset:transfer asset:exception asset:cancel asset:archive asset:visit', 'register', '资产名称', null, 'assetNo custodian date assetState'),
    ('asset:daily asset:monthly asset:detail asset:summary asset:trend asset:progress asset:quarter asset:annual', 'report', '资产名称', '资产净值', 'assetNo period department usage'),
    -- logistics
    ('logistics:order logistics:request logistics:execute logistics:return logistics:quote logistics:contract', 'workflow', '运输线路', '运费', 'carrier waybill weight arrival'),
    ('logistics:reconcile logistics:payment logistics:plan logistics:change', 'register', '配送线路', '结算运费', 'carrier driver plate date'),
    ('logistics:type logistics:group logistics:category logistics:tag logistics:partner logistics:template logistics:dictionary logistics:owner', 'register', '运输线路', null, 'carrier mode driver plate'),
    ('logistics:review logistics:verify logistics:sign logistics:transfer logistics:exception logistics:cancel logistics:archive logistics:visit', 'register', '运输线路', null, 'waybill carrier arrival routeState'),
    ('logistics:daily logistics:monthly logistics:detail logistics:summary logistics:trend logistics:progress logistics:quarter logistics:annual', 'report', '运输线路', '运费', 'period carrier weight passRate'),
    -- plan
    ('plan:order plan:request plan:execute plan:return plan:quote plan:contract', 'workflow', '需求对象', null, 'planned period channel owner'),
    ('plan:reconcile plan:payment plan:plan plan:change', 'workflow', '物料名称', null, 'sku planned unit delivery'),
    ('plan:type plan:group plan:category plan:tag plan:partner plan:template plan:dictionary plan:owner', 'register', '计划对象', null, 'idCode minimum days effective'),
    ('plan:review plan:verify plan:sign plan:transfer plan:exception plan:cancel plan:archive plan:visit', 'register', '排程对象', null, 'line planned finished deadline'),
    ('plan:daily plan:monthly plan:detail plan:summary plan:trend plan:progress plan:quarter plan:annual', 'report', '计划对象', null, 'period planned finished percent'),
    -- project
    ('project:order', 'register', '项目名称', '项目预算', 'project phase start end'),
    ('project:request project:execute project:return project:quote project:contract', 'workflow', '项目名称', '估算金额', 'project start end risk'),
    ('project:reconcile project:payment project:plan project:change', 'register', '项目名称', null, 'milestone owner deadline percent'),
    ('project:type project:group project:category project:tag project:partner project:template project:dictionary project:owner', 'register', '项目名称', null, 'project category phase versionNo'),
    ('project:review project:verify project:sign project:transfer project:exception project:cancel project:archive project:visit', 'workflow', '项目名称', null, 'project milestone risk reviewDate'),
    ('project:daily project:monthly project:detail project:summary project:trend project:progress project:quarter project:annual', 'report', '项目名称', '实际成本', 'period phase hours percent'),
    -- cost
    ('cost:order cost:request cost:execute cost:return cost:quote cost:contract', 'register', '归集项目', '归集金额', 'period costCenter account qty'),
    ('cost:reconcile cost:payment cost:plan cost:change', 'workflow', '核算对象', '核算金额', 'period costCenter account'),
    ('cost:type cost:group cost:category cost:tag cost:partner cost:template cost:dictionary cost:owner', 'register', '成本项目', null, 'idCode costCenter effective valid'),
    ('cost:review cost:verify cost:sign cost:transfer cost:exception cost:cancel cost:archive cost:visit', 'register', '结转项目', '结转金额', 'period costCenter legal effect'),
    ('cost:daily cost:monthly cost:detail cost:summary cost:trend cost:progress cost:quarter cost:annual', 'report', '核算对象', '本期成本', 'period costCenter qty rate'),
    -- budget
    ('budget:order budget:request budget:execute budget:return budget:quote budget:contract', 'workflow', '预算项目', '预算金额', 'year budgetCategory department'),
    ('budget:reconcile budget:payment budget:plan budget:change', 'workflow', '额度用途', '调整金额', 'budgetCategory costCenter date'),
    ('budget:type budget:group budget:category budget:tag budget:partner budget:template budget:dictionary budget:owner', 'register', '预算项目', null, 'budgetCategory costCenter versionNo effective'),
    ('budget:review budget:verify budget:sign budget:transfer budget:exception budget:cancel budget:archive budget:visit', 'workflow', '预算事项', '涉及金额', 'year budgetCategory costCenter usage'),
    ('budget:daily budget:monthly budget:detail budget:summary budget:trend budget:progress budget:quarter budget:annual', 'report', '预算项目', '可用余额', 'period department usage'),
    -- equipment
    ('equipment:order', 'register', '设备名称', null, 'deviceNo model place owner condition'),
    ('equipment:request equipment:execute equipment:return equipment:quote equipment:contract', 'register', '设备名称', null, 'deviceNo engineer date condition'),
    ('equipment:reconcile equipment:payment equipment:plan equipment:change', 'workflow', '设备名称', '维修预算', 'deviceNo engineer plan priority'),
    ('equipment:type equipment:group equipment:category equipment:tag equipment:partner equipment:template equipment:dictionary equipment:owner', 'register', '设备名称', null, 'deviceNo model team serial'),
    ('equipment:review equipment:verify equipment:sign equipment:transfer equipment:exception equipment:cancel equipment:archive equipment:visit', 'register', '设备名称', null, 'deviceNo engineer date effect'),
    ('equipment:daily equipment:monthly equipment:detail equipment:summary equipment:trend equipment:progress equipment:quarter equipment:annual', 'report', '设备名称', null, 'deviceNo period hours errors usage'),
    -- retail
    ('retail:order retail:request retail:execute retail:return retail:quote retail:contract', 'register', '交易摘要', '实收金额', 'product member clerk payType date'),
    ('retail:reconcile retail:payment retail:plan retail:change', 'workflow', '门店事项', '发生金额', 'clerk payment date'),
    ('retail:type retail:group retail:category retail:tag retail:partner retail:template retail:dictionary retail:owner', 'register', '门店名称', null, 'area clerk shift valid'),
    ('retail:review retail:verify retail:sign retail:transfer retail:exception retail:cancel retail:archive retail:visit', 'register', '活动名称', null, 'member clerk date redeem'),
    ('retail:daily retail:monthly retail:detail retail:summary retail:trend retail:progress retail:quarter retail:annual', 'report', '门店名称', '营业额', 'period salesCount volume rate'),
    -- settle
    ('settle:order settle:request settle:execute settle:return settle:quote settle:contract', 'workflow', '结算摘要', '结算金额', 'counterparty direction payment date'),
    ('settle:reconcile settle:payment settle:plan settle:change', 'register', '往来事项', '核销金额', 'counterparty bank terms due'),
    ('settle:type settle:group settle:category settle:tag settle:partner settle:template settle:dictionary settle:owner', 'register', '结算项目', null, 'bank payment terms valid'),
    ('settle:review settle:verify settle:sign settle:transfer settle:exception settle:cancel settle:archive settle:visit', 'register', '票据摘要', '价税合计', 'invoice invoiceType tax date'),
    ('settle:daily settle:monthly settle:detail settle:summary settle:trend settle:progress settle:quarter settle:annual', 'report', '往来事项', '余额', 'period counterparty terms count'),
    -- customer
    ('customer:order customer:request customer:execute customer:return customer:quote customer:contract', 'register', '客户名称', null, 'industry contact rep phase'),
    ('customer:reconcile customer:payment customer:plan customer:change', 'register', '客户名称', null, 'contact phone area rep grade'),
    ('customer:type customer:group customer:category customer:tag customer:partner customer:template customer:dictionary customer:owner', 'register', '客户名称', null, 'industry channel area grade'),
    ('customer:review customer:verify customer:sign customer:transfer customer:exception customer:cancel customer:archive customer:visit', 'register', '客户名称', null, 'contact rep date resolve'),
    ('customer:daily customer:monthly customer:detail customer:summary customer:trend customer:progress customer:quarter customer:annual', 'report', '客户名称', '成交金额', 'period rep count rate'),
    -- service
    ('service:order service:request service:execute service:return service:quote service:contract', 'register', '服务内容', null, 'ticket customer serviceType engineer priority'),
    ('service:reconcile service:payment service:plan service:change', 'register', '服务内容', null, 'ticket engineer plan recordState'),
    ('service:type service:group service:category service:tag service:partner service:template service:dictionary service:owner', 'register', '服务项目', null, 'idCode serviceType engineer valid'),
    ('service:review service:verify service:sign service:transfer service:exception service:cancel service:archive service:visit', 'register', '维修事项', null, 'ticket engineer date resolve'),
    ('service:daily service:monthly service:detail service:summary service:trend service:progress service:quarter service:annual', 'report', '服务项目', '服务费用', 'period count minutes score'),
    -- data
    ('data:order data:request data:execute data:return data:quote data:contract', 'register', '物料名称', null, 'sku model unitType unit valid'),
    ('data:reconcile data:payment data:plan data:change', 'workflow', '数据对象', null, 'source owner versionNo date'),
    ('data:type data:group data:category data:tag data:partner data:template data:dictionary data:owner', 'register', '字典项', null, 'idCode unitType owner effective'),
    ('data:review data:verify data:sign data:transfer data:exception data:cancel data:archive data:visit', 'register', '数据对象', null, 'source versionNo publisher date sync'),
    ('data:daily data:monthly data:detail data:summary data:trend data:progress data:quarter data:annual', 'report', '数据对象', null, 'period source total errors passRate'),
    -- hr
    ('hr:order', 'register', '员工姓名', null, 'staffNo department position hire employment'),
    ('hr:request hr:execute hr:return hr:quote', 'workflow', '员工姓名', null, 'department position hire labor'),
    ('hr:contract', 'register', '员工姓名', null, 'staffNo contractNo signed due labor'),
    ('hr:reconcile hr:payment hr:plan hr:change', 'workflow', '员工姓名', null, 'staffNo position newDept effective'),
    ('hr:type hr:group hr:category hr:tag hr:partner hr:template hr:dictionary hr:owner', 'register', '人事项目', null, 'department position owner valid'),
    ('hr:review hr:verify hr:sign hr:transfer hr:exception hr:cancel hr:archive hr:visit', 'register', '员工姓名', null, 'staffNo position date legal'),
    ('hr:daily', 'report', '员工姓名', null, 'staffNo department position hire employment'),
    ('hr:monthly hr:detail hr:summary hr:trend', 'report', '统计对象', null, 'period department size rate'),
    ('hr:progress', 'report', '员工姓名', null, 'staffNo department contractNo due'),
    -- attendance
    ('attendance:order', 'workflow', '请假事由', null, 'employee leaveType fromTime toTime'),
    ('attendance:request', 'workflow', '加班事由', null, 'employee fromTime toTime project'),
    ('attendance:execute', 'register', '外勤事由', null, 'employee location attendTime'),
    ('attendance:return attendance:quote attendance:contract', 'workflow', '申请事由', null, 'employee shift fromTime toTime'),
    ('attendance:reconcile attendance:payment attendance:plan attendance:change', 'register', '排班事项', null, 'employee shift date location'),
    ('attendance:type attendance:group attendance:category attendance:tag attendance:partner attendance:template attendance:dictionary attendance:owner', 'register', '规则名称', null, 'department shift location effective'),
    ('attendance:review attendance:verify attendance:sign attendance:transfer attendance:exception attendance:cancel attendance:archive attendance:visit', 'workflow', '考勤事项', null, 'employee leaveType period duration'),
    ('attendance:daily attendance:monthly', 'report', '出勤事项', null, 'employee period actualDays late'),
    ('attendance:detail', 'report', '打卡事项', null, 'employee location attendTime shift'),
    ('attendance:summary', 'report', '员工姓名', null, 'department leaveType balance'),
    ('attendance:trend attendance:progress', 'report', '统计事项', null, 'employee period late hours'),
    -- meeting
    ('meeting:order meeting:request', 'register', '会议主题', null, 'room organizer fromTime toTime meetingState'),
    ('meeting:execute meeting:return', 'register', '会议主题', null, 'room organizer date participants meetingState'),
    ('meeting:quote meeting:contract', 'register', '会议议题', null, 'organizer room date minutes'),
    ('meeting:reconcile meeting:payment meeting:plan meeting:change', 'register', '会议主题', null, 'room organizer date participants'),
    ('meeting:type meeting:group meeting:category meeting:tag meeting:partner meeting:template meeting:dictionary meeting:owner', 'register', '会议资源', null, 'room seats location owner'),
    ('meeting:review meeting:verify meeting:sign meeting:transfer meeting:exception meeting:cancel meeting:archive meeting:visit', 'register', '会议主题', null, 'organizer meetingType date participants'),
    ('meeting:daily', 'report', '会议主题', null, 'room organizer fromTime toTime'),
    ('meeting:monthly meeting:detail meeting:summary meeting:trend meeting:progress', 'report', '会议主题', null, 'period room participants minutes usage'),
    -- travel
    ('travel:order travel:request travel:execute travel:return travel:quote travel:contract', 'workflow', '出差事由', '预计费用', 'traveller city transport start end'),
    ('travel:reconcile travel:payment travel:plan travel:change', 'workflow', '行程事项', '差旅金额', 'traveller city transport date'),
    ('travel:type travel:group travel:category travel:tag travel:partner travel:template travel:dictionary travel:owner', 'register', '差旅项目', null, 'city transport grade effective'),
    ('travel:review travel:verify travel:sign travel:transfer travel:exception travel:cancel travel:archive travel:visit', 'register', '行程事项', null, 'traveller city start end effect'),
    ('travel:daily travel:monthly travel:detail travel:summary travel:trend travel:progress', 'report', '出行事项', '差旅费用', 'period traveller city days'),
    -- document
    ('document:order document:request document:execute document:return document:quote document:contract', 'workflow', '公文标题', null, 'fileNo office secrecy priority'),
    ('document:reconcile document:payment document:plan document:change', 'register', '来文标题', null, 'fileNo office receive legal'),
    ('document:type document:group document:category document:tag document:partner document:template document:dictionary document:owner', 'register', '规范名称', null, 'office secrecy versionNo effective'),
    ('document:review document:verify document:sign document:transfer document:exception document:cancel document:archive document:visit', 'register', '公文标题', null, 'fileNo legal deadline effect'),
    ('document:daily document:monthly document:detail document:summary document:trend document:progress', 'report', '公文标题', null, 'period office count percent'),
    -- archive
    ('archive:order archive:request archive:execute archive:return archive:quote archive:contract', 'register', '档案名称', null, 'archives shelf secrecy retention date'),
    ('archive:reconcile archive:payment archive:plan archive:change', 'workflow', '档案名称', null, 'archives borrower date returnDate'),
    ('archive:type archive:group archive:category archive:tag archive:partner archive:template archive:dictionary archive:owner', 'register', '档案名称', null, 'archives shelf custodian retention'),
    ('archive:review archive:verify archive:sign archive:transfer archive:exception archive:cancel archive:archive archive:visit', 'register', '档案名称', null, 'archives custodian date effect'),
    ('archive:daily archive:monthly archive:detail archive:summary archive:trend archive:progress', 'report', '案卷名称', null, 'period archives count usage'),
    -- train
    ('train:order train:request train:execute train:return train:quote train:contract', 'workflow', '课程名称', null, 'teacher classroom start end'),
    ('train:reconcile train:payment train:plan train:change', 'register', '课程名称', null, 'teacher credits hours effect'),
    ('train:type train:group train:category train:tag train:partner train:template train:dictionary train:owner', 'register', '课程名称', null, 'teacher category credits valid'),
    ('train:review train:verify train:sign train:transfer train:exception train:cancel train:archive train:visit', 'register', '课程名称', null, 'teacher classroom date trainees'),
    ('train:daily train:monthly train:detail train:summary train:trend train:progress', 'report', '课程名称', null, 'period trainees credits passRate'),
    -- vehicle
    ('vehicle:order vehicle:request vehicle:execute vehicle:return', 'workflow', '用车事由', null, 'plate driver route fromTime toTime'),
    ('vehicle:quote vehicle:contract', 'workflow', '租车事由', '租赁费用', 'vehicleType supplier start end'),
    ('vehicle:reconcile vehicle:payment vehicle:plan vehicle:change', 'register', '费用事由', '费用金额', 'plate driver date distance'),
    ('vehicle:type vehicle:group vehicle:category vehicle:tag vehicle:partner vehicle:template vehicle:dictionary vehicle:owner', 'register', '车辆名称', null, 'plate vehicleType driver distance'),
    ('vehicle:review vehicle:verify vehicle:sign vehicle:transfer vehicle:exception vehicle:cancel vehicle:archive vehicle:visit', 'register', '用车事由', null, 'plate driver route date effect'),
    ('vehicle:daily vehicle:monthly vehicle:detail vehicle:summary vehicle:trend vehicle:progress', 'report', '用车事项', '行车费用', 'period plate distance count'),
    -- facility
    ('facility:order facility:request facility:execute facility:return facility:quote facility:contract', 'register', '设施名称', null, 'ticket building engineer priority repairState'),
    ('facility:reconcile facility:payment facility:plan facility:change', 'workflow', '申请事项', null, 'building floors desk apply'),
    ('facility:type facility:group facility:category facility:tag facility:partner facility:template facility:dictionary facility:owner', 'register', '设施名称', null, 'building floors owner valid'),
    ('facility:review facility:verify facility:sign facility:transfer facility:exception facility:cancel facility:archive facility:visit', 'register', '保障事项', null, 'building owner date effect'),
    ('facility:daily facility:monthly facility:detail facility:summary facility:trend facility:progress', 'report', '设施名称', null, 'period building count errors usage')
) v(codes,kind,title_label,amount_label,fields)
cross join lateral string_to_table(v.codes,' ') code;

-- V3 已录入数据但没有专用表单的菜单也要匹配。自建菜单继续使用通用表单。
insert into document_template(resource,title_label,amount_label,example,kind,fields)
select s.resource,s.title_label,s.amount_label,'',s.kind,
       (select jsonb_agg(jsonb_build_object('key',f.key,'label',f.label,'type',f.type,
            'options',case when f.type='choice' then f.choices else array[]::text[] end) order by k.ord)
        from unnest(s.keys) with ordinality k(key,ord) join field_spec f using(key))
from list_spec s
where exists (select from document_template t where t.resource=s.resource)
   or exists (select from document d where d.resource=s.resource)
on conflict (resource) do update set kind=excluded.kind, fields=excluded.fields,
    title_label=excluded.title_label, amount_label=excluded.amount_label;

-- 仅为预置样例拆分真实字段。用户录入的旧记录仍保留原文，空缺字段可在编辑时补齐。
create temporary table sample_source on commit drop as
with candidates as (
    select d.id,d.title,d.resource,d.tenant,d.updated_at,
           regexp_replace(d.title,' · [^ ]+$','') as original,
           t.fields,t.amount_label,
           d.title=any(array[
                '华东客户现场支持差旅费','展会现场备用金','年度供应商大会备用金核销','明远物业 · 园区物业费','新员工培训场地租用','生产部 · A4 打印纸 5 包','会议室 · 无线投屏器 2 套','项目组 · 便携投影仪 1 台','框架采购协议 · 合同专用章 · 2 份','恒远科技 · 陈先生 · 项目验收','装配车间减速机采购','实验室手持测温仪 8 台','华东仓 · 工业轴承 200 套','连接线 12 条 · 规格不符','自动化产线传感器年度询价','数控刀具年度供货合同','锐达机电 · 11 月零件对账','恒远科技 · 设备验收尾款','下一季度生产辅料采购计划','装配工位改造 · 增订工具车','中心仓 · 低压断路器到货','二号车间 · 领用线缆 4 卷','研发备件仓 · 季度盘点','中心仓 → 华东仓 · 托盘 50 个','库位复核 · 标签纸实存差异','液压阀 30 件 · 来料待检','电机 6 台 · 复检合格','周转箱 5 个 · 搬运破损','防护手套 · 最低库存 200 双','润滑油 · 批次号更正',
                '生产线配套零件采购','财务部办公设备采购','业务组耗材补充','园区设备更新申请',
                '华东仓入库单','备用电源入库','客户现场差旅报销','联合采购会议费用',
                '发票寄送费用','客户培训临时周转金','外地巡检借款核销','天海通信 · 专线服务费',
                '供应商考察差旅预算','财务部 · 档案盒 12 个','财务室 · 碎纸机 1 台','财务部 · 备用键盘 2 个',
                '银行询证函 · 财务专用章 · 1 份','致远会计师事务所 · 王女士 · 年审对接','财务部高速扫描仪 1 台','中心仓 · 热敏纸 50 箱',
                '票据打印机 1 台 · 到货破损','财务共享中心扫描设备询价','办公设备维保服务合同','启明办公 · 10 月耗材对账',
                '启明办公 · 打印耗材月结','会计档案整理用品采购计划','财务软件服务 · 增加许可席位','财务室 · 领用打印硒鼓 6 个',
                '南区周转仓 · 月末盘点','华东仓 → 南区仓 · 标签纸 10 箱','退料复盘 · 账实差异','热敏纸 5 箱 · 包装受潮',
                '墨盒 12 盒 · 质检放行','塑封膜 2 箱 · 浸水报损','打印硒鼓 · 最低库存 6 个','封箱胶带 · 批次拆分'
           ]) as legacy
    from document d join document_template t using(resource)
    where d.version<=2 and t.fields<>'[]'
), identified as (
    select *,case when legacy then title else original end as topic_text
    from candidates
    -- V3 在一个事务内按应用整批写入，单次业务导入上限为 200。
    where legacy or (title like '% · %' and updated_at in (
        select updated_at from candidates group by updated_at having count(*)>200
    ))
)
select *, string_to_array(replace(topic_text,' · ','·'),'·') as parts,
       (row_number() over(partition by resource,tenant order by id)-1)::int as n
from identified;

-- 同一行的关联字段使用相同的业务对象和日期基准。
with entries as (
    select s.*,f.key,f.type,f.choices, f.choices[1] as first_value,
           current_date - (s.n*3+s.tenant) as work_day,
           regexp_match(s.topic_text,'([0-9]+) *([件套箱个台卷条盒组米双包把块吨支副本份])') as measure
    from sample_source s
    cross join lateral jsonb_array_elements(s.fields) item
    join field_spec f on f.key=item->>'key'
), values_by_field as (
    select id,key,case
        when key='supplier' and resource in ('purchase:reconcile','purchase:payment') and parts[2] is not null then parts[1]
        when key='payee' and parts[2] is not null then parts[1]
        when key='receiverDept' and parts[2] is not null then parts[1]
        when key='reason' and parts[2]=any(choices) then parts[2]
        when key='warehouse' and topic_text='华东仓入库单' then '华东仓'
        when key='origin' and topic_text like '% → %' then split_part(parts[1],' → ',1)
        when key='origin' and parts[1] like '%仓' then parts[1]
        when key='destination' and topic_text like '% → %' then split_part(parts[1],' → ',2)
        when key='destination' and parts[1] in ('北区仓','南区仓') then '南京仓'
        when key='company' then parts[1]
        when key='visitPurpose' then parts[3]
        when key='position' and resource like 'hr:%' then parts[2]
        when key='seal' and parts[2]=any(choices) then parts[2]
        when key='warehouse' and parts[1] like '%仓' then parts[1]
        when key='city' and resource like 'travel:%' then parts[1]
        when key='customer' and resource like 'sales:%' then parts[1]
        when key='qty' and measure is not null then measure[1]
        when key='unit' and measure[2]=any(choices) then measure[2]
        when key='unit' and legacy then '批'
        when key='unit' and parts[2] in ('电机','减速机','水泵') then '台'
        when key='unit' and parts[2] in ('铝型材','电缆','线束') then '米'
        when key='unit' then '件'
        when key='copies' and measure[2]='份' then measure[1]
        when key='year' then extract(year from work_day)::text
        when key='rank' then (n+1)::text
        when key='employee' and resource like 'attendance:%' then parts[1]
        when key='expense' and topic_text ~ '差旅|出差|考察|巡检' then '差旅费'
        when key='expense' and topic_text ~ '会议|大会' then '会议费'
        when key='expense' and topic_text like '%培训%' then '培训费'
        when key='expense' and topic_text ~ '维护|检测|审计|寄送|布置' then '服务费'
        when key='expense' then '办公费'
        when key='actual' then greatest(0,1+(n*7+tenant)%90+n%5-2)::text
        when key='minimum' and resource='stock:plan' and measure is not null then measure[1]
        when key='quality' then round(100*(73+n%8-((n*7)%3))::numeric/(73+n%8))::text
        when key='checks' then (73+n%8)::text
        when key='defects' then ((n*7)%3)::text
        when key='result' then (array['合格','复检','不合格'])[1+n%3]
        when key='percent' and fields @> '[{"key":"planned"}]' then round(100*(121+n*2)/200.0)::text
        when key='planned' then '200'
        when key='finished' then (121+n*2)::text
        when type='integer' then (1+(n*7+tenant)%first_value::int)::text
        when type='percent' then (first_value::int-n%15)::text
        when type='date' then to_char(work_day+first_value::int,'YYYY-MM-DD')
        when type='month' then to_char(work_day - make_interval(months=>n%6),'YYYY-MM')
        when type='datetime-local' then to_char(work_day+make_time(8+n%7+first_value::int,30,0),'YYYY-MM-DD"T"HH24:MI')
        when type='text' and cardinality(choices)=1 then first_value||'-'||lpad(id::text,6,'0')
        else choices[1+(n+tenant+length(key))%cardinality(choices)]
    end as value
    from entries
), grouped as (
    select id,jsonb_object_agg(key,value) as data from values_by_field group by id
)
update document d set details=g.data,
    title=case
        when s.resource in ('purchase:payment','purchase:reconcile','office:payment') and s.parts[2] is not null then s.parts[2]
        when s.resource='stock:plan' then s.parts[1]
        when t.title_label='访客姓名' then s.parts[2]
        when t.title_label in ('员工姓名','来访单位','仓库名称','车辆名称','用印文件','印章名称') then s.parts[1]
        when t.title_label in ('出差事由','用车事由','请假事由','加班事由','外勤事由','销售商品','商品名称','设施名称') then coalesce(s.parts[2],s.topic_text)
        when s.resource like 'hr:%' and t.title_label='人事项目' then s.parts[2]
        when jsonb_exists(g.data,'qty') and jsonb_exists(g.data,'unit') then
            regexp_replace(case when s.resource in ('purchase:return','stock:payment','stock:contract') and s.legacy then s.parts[1]
                                when s.parts[1] like '%仓' or s.resource in ('office:request','office:contract','office:change','office:sign')
                                then coalesce(s.parts[2],s.topic_text) else s.topic_text end,
                           ' *[0-9]+ *[件套箱个台卷条盒组米双包把块吨支副本]$','')
        when s.resource like 'stock:%' and s.parts[1] like '%仓' then s.parts[2]
        else s.topic_text end,
    amount=case when not s.legacy and t.amount_label is not null and d.amount=0
                then (s.n+2)*615.50 else d.amount end
from sample_source s join grouped g using(id) join document_template t using(resource)
where d.id=s.id;

-- 录入示例来自迁移后的样例，不能取用户后来录入的内容。
update document_template t set example=sample.title
from (select distinct on (d.resource) d.resource,d.title
      from document d join sample_source s using(id)
      order by d.resource,d.id desc) sample
where t.resource=sample.resource;
