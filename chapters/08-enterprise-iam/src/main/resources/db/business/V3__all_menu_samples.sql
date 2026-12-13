-- 与权限中心 V3 的预置目录按权限码对应。业务库独立迁移，不跨库查询或修改授权。
-- 每组提供 13 个业务对象、金额基准，以及涉及金额和无需金额的两组菜单。
create temporary table seed_menu (
    resource text primary key, label text not null,
    topics text[] not null check (cardinality(topics)=13), base_amount int not null
) on commit drop;

insert into seed_menu(resource,label,topics,base_amount)
select menu.key,menu.value,c.topics,case when jsonb_exists(c.priced,menu.key) then c.price else 0 end
from (values
    -- purchase
    ('erp', array['精密轴承200套','工业网关12台','包装纸箱800件','防静电手套500双','数控刀片60盒','传动皮带80条',
                   '车间工具柜6组','仪表线缆300米','热敏标签纸40箱','气动阀门24件','装配工装8套','条码扫描枪15把','办公椅30把'], 12500, '{
        "purchase:order":"采购订单", "purchase:change":"采购变更", "purchase:review":"订单审批",
        "purchase:verify":"交期确认", "purchase:transfer":"订单跟催", "purchase:cancel":"订单关闭",
        "purchase:request":"采购申请", "purchase:plan":"采购计划", "purchase:type":"采购需求池",
        "purchase:group":"需求合并", "purchase:category":"请购类型", "purchase:execute":"采购入库",
        "purchase:return":"采购退货", "purchase:sign":"到货签收", "purchase:exception":"收货差异",
        "purchase:visit":"供应商补货", "purchase:contract":"采购合同"
    }'::jsonb, '{
        "purchase:owner":"采购员分工", "purchase:archive":"合同归档", "purchase:progress":"履约进度"
    }'::jsonb),
    -- sourcing
    ('erp', array['华东仓货架扩建','生产辅料年度集采','数控设备维保','实验室检测仪','物流包装耗材','新厂区照明改造',
                   '车间空压机','备件周转箱','园区安保服务','工业传感器','办公终端更新','冷链运输服务','生产线自动化改造'], 85000, '{
        "purchase:quote":"采购询价", "purchase:partner":"询价邀请", "purchase:template":"报价单模板",
        "purchase:tag":"报价比选", "purchase:dictionary":"采购价目表", "purchase:daily":"招标公告",
        "purchase:monthly":"投标登记", "purchase:detail":"评标记录", "purchase:summary":"中标通知"
    }'::jsonb, '{}'::jsonb),
    -- payables
    ('erp', array['瑞达机电·轴承尾款','宏远包装·纸箱月结','星云科技·网关预付款','长盛物流·华东运费','城北五金·工具款','蓝海仪器·校验服务',
                   '鼎新材料·铝材货款','光华印务·标签月结','康达劳保·防护用品','启程办公·设备租赁','瀚通电气·变频器','锦川工业·模具款','明远物业·维修服务'], 16800, '{
        "purchase:reconcile":"采购对账", "purchase:payment":"采购付款", "purchase:trend":"采购发票",
        "purchase:quarter":"应付账龄", "purchase:annual":"付款计划执行表"
    }'::jsonb, '{}'::jsonb),
    -- stock
    ('erp', array['中心仓·轴承','华东仓·控制板','备件仓·减速机','原料仓·铝型材','成品仓·电机','北区仓·密封圈',
                   '冷藏库·胶黏剂','周转仓·托盘','包材仓·纸箱','南区仓·刀具','线边仓·线束','东区仓·电缆','退货仓·接插件'], 4600, '{
        "stock:payment":"库存报损", "stock:summary":"库存余额表"
    }'::jsonb, '{
        "stock:execute":"库存盘点", "stock:return":"仓库调拨", "stock:quote":"库存调整",
        "stock:contract":"库存冻结", "stock:reconcile":"库存解冻", "stock:plan":"安全库存",
        "stock:change":"批次调整", "stock:type":"仓库档案", "stock:group":"库区划分",
        "stock:category":"货架货位", "stock:tag":"条码标签", "stock:partner":"货主档案",
        "stock:template":"盘点模板", "stock:dictionary":"计量换算", "stock:owner":"保管员分工",
        "stock:daily":"即时库存", "stock:monthly":"库存月结", "stock:detail":"收发存明细",
        "stock:trend":"库龄分析", "stock:progress":"临期预警", "stock:quarter":"呆滞物料",
        "stock:annual":"库存周转率"
    }'::jsonb),
    -- warehouse
    ('erp', array['华东仓·传感器40个','中心仓·电机12台','备件仓·皮带80条','周转仓·托盘24件','南区仓·控制板30块','包装仓·纸箱200件',
                   '北区仓·阀门20套','成品仓·水泵6台','原料仓·钢板10吨','线边仓·轴承60套','东区仓·滤芯50个','西区仓·线缆300米','中转仓·工具箱18个'], 7600, '{
        "stock:receipt":"入库单", "stock:request":"出库单"
    }'::jsonb, '{
        "stock:review":"收货质检", "stock:verify":"出库复核", "stock:sign":"交货签收",
        "stock:transfer":"库内移位", "stock:exception":"拣货差异", "stock:cancel":"撤销发运",
        "stock:archive":"退仓登记", "stock:visit":"破损索赔"
    }'::jsonb),
    -- sales
    ('erp', array['嘉禾电子·控制器','新锐机械·伺服电机','华茂工业·连接器','瑞丰制造·装配线','鼎盛科技·工业网关','中恒物流·分拣设备',
                   '安达电气·控制柜','德川机电·减速机','联创智能·传感器','星辰汽车·线束','东林装备·液压阀','和信仪表·压力计','启航设备·水泵'], 41800, '{
        "sales:order":"销售订单", "sales:request":"报价申请", "sales:execute":"销售报价",
        "sales:return":"订单退订", "sales:quote":"价格申请", "sales:contract":"销售合同",
        "sales:reconcile":"销售对账", "sales:payment":"回款登记", "sales:plan":"发货计划",
        "sales:change":"订单变更", "sales:template":"报价模板", "sales:dictionary":"价格清单",
        "sales:archive":"销售退货", "sales:daily":"销售日报", "sales:monthly":"业绩月报"
    }'::jsonb, '{
        "sales:type":"销售渠道", "sales:group":"客户分群", "sales:category":"商品目录",
        "sales:tag":"促销标签", "sales:partner":"经销商档案", "sales:owner":"销售区域",
        "sales:review":"信用审核", "sales:verify":"交期确认", "sales:sign":"客户签收",
        "sales:transfer":"发货通知", "sales:exception":"缺货处理", "sales:cancel":"换货申请",
        "sales:visit":"补发登记", "sales:detail":"订单明细", "sales:summary":"客户贡献",
        "sales:trend":"销售趋势", "sales:progress":"目标达成率", "sales:quarter":"渠道业绩",
        "sales:annual":"商品排行"
    }'::jsonb),
    -- finance
    ('erp', array['一季度材料款','二季度销售收入','三季度设备租金','四季度维护费','华东区差旅费','园区水电费',
                   '年度审计费','生产设备折旧','总部办公费','技术服务收入','仓储物流费用','车间维修费','研发项目支出'], 31600, '{
        "finance:order":"记账凭证", "finance:request":"费用申请", "finance:execute":"凭证过账",
        "finance:return":"凭证冲销", "finance:quote":"凭证复核", "finance:contract":"凭证结转",
        "finance:reconcile":"银行对账", "finance:payment":"付款申请", "finance:plan":"资金计划",
        "finance:change":"资金调拨", "finance:review":"试算平衡", "finance:verify":"期末调汇",
        "finance:sign":"收支核对", "finance:transfer":"损益结转", "finance:exception":"差错更正",
        "finance:cancel":"反结账申请", "finance:archive":"月末结账", "finance:visit":"期初余额",
        "finance:daily":"现金日记账", "finance:monthly":"银行日记账", "finance:detail":"科目明细账",
        "finance:summary":"科目余额表", "finance:trend":"资产负债表", "finance:progress":"利润表",
        "finance:quarter":"现金流量表", "finance:annual":"财务指标"
    }'::jsonb, '{
        "finance:type":"会计科目", "finance:group":"核算维度", "finance:category":"辅助核算",
        "finance:tag":"币种汇率", "finance:partner":"银行账户", "finance:template":"凭证模板",
        "finance:dictionary":"会计期间", "finance:owner":"现金流项目"
    }'::jsonb),
    -- production
    ('erp', array['一车间·伺服电机','二车间·精密齿轮','冲压线·支架','装配线·减速机','试制组·控制板','包装线·电气柜',
                   '机加组·联轴器','绕线组·线圈','焊接班·机架','涂装线·外壳','注塑线·连接器','三车间·阀体','总装班·水泵'], 12000, '{}'::jsonb, '{
        "production:order":"生产订单", "production:request":"生产领料", "production:execute":"车间报工",
        "production:return":"生产退料", "production:quote":"完工入库", "production:contract":"委外加工",
        "production:reconcile":"工序派工", "production:payment":"补料申请", "production:plan":"排产计划",
        "production:change":"工单变更", "production:type":"车间档案", "production:group":"班组管理",
        "production:category":"工艺路线", "production:tag":"工序清单", "production:partner":"生产线档案",
        "production:template":"作业指导书", "production:dictionary":"标准工时", "production:owner":"工位配置",
        "production:review":"开工确认", "production:verify":"首件检验", "production:sign":"工序移交",
        "production:transfer":"交接班", "production:exception":"停线登记", "production:cancel":"工单暂停",
        "production:archive":"返工处理", "production:visit":"报废登记", "production:daily":"生产日报",
        "production:monthly":"完工月报", "production:detail":"工时明细", "production:summary":"在制品统计",
        "production:trend":"产能利用率", "production:progress":"工单进度", "production:quarter":"物料消耗",
        "production:annual":"生产达成率"
    }'::jsonb),
    -- quality
    ('erp', array['精密轴承·A21批','控制器·B16批','电机绕组·C03批','铝合金外壳·D09批','压力阀·E12批','电缆·F08批',
                   '密封圈·G11批','齿轮组件·H04批','陶瓷滤芯·J18批','散热片·K22批','端子线·L01批','绝缘板·M05批','连接器·N10批'], 0, '{}'::jsonb, '{
        "quality:order":"来料检验", "quality:request":"送检申请", "quality:execute":"过程检验",
        "quality:return":"退货检验", "quality:quote":"成品检验", "quality:contract":"委外检验",
        "quality:reconcile":"抽样登记", "quality:payment":"留样登记", "quality:plan":"复检计划",
        "quality:change":"样品销毁", "quality:type":"检验项目", "quality:group":"检验方案",
        "quality:category":"缺陷分类", "quality:tag":"抽样标准", "quality:partner":"检测机构",
        "quality:template":"检验报告模板", "quality:dictionary":"检测设备", "quality:owner":"检验员资质",
        "quality:review":"不合格评审", "quality:verify":"复检确认", "quality:sign":"让步接收",
        "quality:transfer":"返工跟踪", "quality:exception":"质量异常", "quality:cancel":"纠正措施",
        "quality:archive":"改进验收", "quality:visit":"客诉分析", "quality:daily":"质量日报",
        "quality:monthly":"合格率月报", "quality:detail":"不良品明细", "quality:summary":"缺陷分布",
        "quality:trend":"质量趋势", "quality:progress":"整改进度", "quality:quarter":"供应商质量",
        "quality:annual":"批次追溯"
    }'::jsonb),
    -- supplier
    ('erp', array['锐达机电','宏远包装','星云科技','安捷物流','晨光五金','蓝海仪器',
                   '鼎新材料','光华印务','康达劳保','启程办公','瀚通电气','锦川工业','恒信轴承'], 32000, '{
        "supplier:contract":"合作协议", "supplier:trend":"价格波动"
    }'::jsonb, '{
        "supplier:order":"供应商档案", "supplier:request":"准入申请", "supplier:execute":"资质审查",
        "supplier:return":"准入复审", "supplier:quote":"现场考察", "supplier:reconcile":"供货清单",
        "supplier:payment":"结算账户", "supplier:plan":"年审计划", "supplier:change":"资料变更",
        "supplier:type":"供应商类型", "supplier:group":"供应商分级", "supplier:category":"供应品类",
        "supplier:tag":"供方标签", "supplier:partner":"联系人信息", "supplier:template":"评估模板",
        "supplier:dictionary":"资质证照", "supplier:owner":"采购对接人", "supplier:review":"供方初评",
        "supplier:verify":"绩效复评", "supplier:sign":"供货验收", "supplier:transfer":"分级调整",
        "supplier:exception":"违约登记", "supplier:cancel":"暂停合作", "supplier:archive":"淘汰管理",
        "supplier:visit":"整改回访", "supplier:daily":"证照到期预警", "supplier:monthly":"供货月报",
        "supplier:detail":"交付明细", "supplier:summary":"质量评分", "supplier:progress":"整改跟踪",
        "supplier:quarter":"供货及时率", "supplier:annual":"供方排行"
    }'::jsonb),
    -- contract
    ('erp', array['设备维保协议','仓库租赁合同','技术咨询协议','物流运输合同','软件许可协议','园区保洁合同',
                   '采购框架协议','产线改造合同','广告制作合同','产品代理协议','检测服务合同','厂房装修合同','保密服务协议'], 86500, '{
        "contract:order":"合同台账", "contract:request":"合同起草", "contract:execute":"合同会签",
        "contract:return":"退回修订", "contract:quote":"合同报价", "contract:contract":"框架协议",
        "contract:reconcile":"履约登记", "contract:payment":"合同收付款", "contract:plan":"履约计划",
        "contract:change":"合同变更", "contract:dictionary":"付款条件", "contract:detail":"收付款明细",
        "contract:summary":"合同金额统计", "contract:quarter":"保证金台账"
    }'::jsonb, '{
        "contract:type":"合同类型", "contract:group":"条款库", "contract:category":"风险条款",
        "contract:tag":"签约主体", "contract:partner":"合作方档案", "contract:template":"合同范本",
        "contract:owner":"合同经办人", "contract:review":"法务审核", "contract:verify":"签署审批",
        "contract:sign":"电子签章", "contract:transfer":"正本移交", "contract:exception":"违约处理",
        "contract:cancel":"解除申请", "contract:archive":"合同归档", "contract:visit":"续签申请",
        "contract:daily":"到期提醒", "contract:monthly":"签约月报", "contract:trend":"风险预警",
        "contract:progress":"执行进度", "contract:annual":"续约清单"
    }'::jsonb),
    -- asset
    ('erp', array['研发部工作站','会议室投影仪','财务室扫描仪','装配线机械臂','华东仓叉车','实验室示波器',
                   '机房服务器','培训室一体机','行政部商务车','检验室显微镜','前台打印机','一车间空压机','园区配电柜'], 16400, '{
        "asset:order":"资产卡片", "asset:request":"购置申请", "asset:execute":"到货验收",
        "asset:return":"购置退货", "asset:quote":"资产估值", "asset:contract":"租赁合同",
        "asset:verify":"折旧计提", "asset:archive":"资产出售"
    }'::jsonb, '{
        "asset:reconcile":"资产领用", "asset:payment":"资产归还", "asset:plan":"资产借用",
        "asset:change":"资产调拨", "asset:type":"资产类别", "asset:group":"资产组",
        "asset:category":"存放地点", "asset:tag":"资产标签", "asset:partner":"保管单位",
        "asset:template":"卡片模板", "asset:dictionary":"折旧方法", "asset:owner":"责任人登记",
        "asset:review":"资产盘点", "asset:sign":"资产维修", "asset:transfer":"资产移交",
        "asset:exception":"盘盈盘亏", "asset:cancel":"资产报废", "asset:visit":"闲置调剂",
        "asset:daily":"新增资产清单", "asset:monthly":"折旧月报", "asset:detail":"资产变动明细",
        "asset:summary":"资产净值表", "asset:trend":"资产利用率", "asset:progress":"盘点进度",
        "asset:quarter":"租赁到期提醒", "asset:annual":"资产分布"
    }'::jsonb),
    -- logistics
    ('erp', array['上海至苏州·整车','宁波至杭州·零担','广州至深圳·同城','成都至重庆·专线','无锡至南京·加急','武汉至长沙·干线',
                   '北京至天津·整车','青岛至济南·零担','佛山至厦门·专线','合肥至上海·返程','西安至郑州·干线','东莞至广州·短驳','嘉兴至宁波·整车'], 3600, '{
        "logistics:order":"运输委托", "logistics:request":"派车申请", "logistics:execute":"发运单",
        "logistics:return":"退货运输", "logistics:quote":"运费报价", "logistics:contract":"承运合同",
        "logistics:reconcile":"运费对账", "logistics:payment":"运费结算", "logistics:plan":"配送计划",
        "logistics:change":"改派车辆"
    }'::jsonb, '{
        "logistics:type":"运输方式", "logistics:group":"车队档案", "logistics:category":"配送线路",
        "logistics:tag":"运输区域", "logistics:partner":"承运商档案", "logistics:template":"装箱模板",
        "logistics:dictionary":"运价维护", "logistics:owner":"司机档案", "logistics:review":"提货登记",
        "logistics:verify":"装车复核", "logistics:sign":"签收回单", "logistics:transfer":"中转交接",
        "logistics:exception":"运输异常", "logistics:cancel":"运输取消", "logistics:archive":"货损理赔",
        "logistics:visit":"配送回访", "logistics:daily":"发运日报", "logistics:monthly":"运费月报",
        "logistics:detail":"运单明细", "logistics:summary":"运量汇总", "logistics:trend":"运费趋势",
        "logistics:progress":"在途追踪", "logistics:quarter":"准时送达率", "logistics:annual":"装载率分析"
    }'::jsonb),
    -- plan
    ('erp', array['伺服电机·一季度','工控机·二季度','减速机·三季度','智能仪表·四季度','水泵·首批量产','传动轴·旺季备货',
                   '控制器·新线投产','充电桩·出口订单','线束·客户追加','阀门·安全库存','轴承·月度补货','滤芯·年度需求','电气柜·试制'], 29000, '{}'::jsonb, '{
        "plan:order":"需求预测", "plan:request":"预测调整", "plan:execute":"需求运算",
        "plan:return":"预测冲减", "plan:quote":"销售预测", "plan:contract":"需求评审",
        "plan:reconcile":"物料需求运算", "plan:payment":"建议采购单", "plan:plan":"主生产计划",
        "plan:change":"计划变更", "plan:type":"计划方案", "plan:group":"计划组",
        "plan:category":"日历管理", "plan:tag":"安全期设置", "plan:partner":"供需关系",
        "plan:template":"运算模板", "plan:dictionary":"批量规则", "plan:owner":"计划员配置",
        "plan:review":"产能评估", "plan:verify":"负荷分析", "plan:sign":"计划下达",
        "plan:transfer":"订单拆分", "plan:exception":"缺料处理", "plan:cancel":"计划冻结",
        "plan:archive":"计划解冻", "plan:visit":"滚动排程", "plan:daily":"供需平衡表",
        "plan:monthly":"产销月报", "plan:detail":"物料需求明细", "plan:summary":"缺料清单",
        "plan:trend":"预测准确率", "plan:progress":"计划执行跟踪", "plan:quarter":"交期模拟",
        "plan:annual":"产能缺口"
    }'::jsonb),
    -- project
    ('erp', array['华东仓扩建','产线数字化','园区光伏一期','财务共享中心','客服平台升级','海外渠道拓展',
                   '主数据治理','智能质检试点','新品试制','研发实验室搬迁','设备联网改造','物流路线优化','供应商协同平台'], 128000, '{
        "project:order":"项目档案", "project:request":"立项申请", "project:execute":"可行性评估",
        "project:return":"项目暂停", "project:quote":"项目估算", "project:contract":"项目协议",
        "project:summary":"成本汇总", "project:trend":"预算偏差"
    }'::jsonb, '{
        "project:reconcile":"任务分派", "project:payment":"进度填报", "project:plan":"里程碑计划",
        "project:change":"项目变更", "project:type":"项目类型", "project:group":"项目团队",
        "project:category":"任务分解", "project:tag":"项目标签", "project:partner":"项目干系人",
        "project:template":"项目模板", "project:dictionary":"交付标准", "project:owner":"项目经理",
        "project:review":"阶段评审", "project:verify":"成果复核", "project:sign":"交付验收",
        "project:transfer":"项目移交", "project:exception":"风险登记", "project:cancel":"项目终止",
        "project:archive":"结项归档", "project:visit":"项目复盘", "project:daily":"项目周报",
        "project:monthly":"项目月报", "project:detail":"工时明细", "project:progress":"里程碑进度",
        "project:quarter":"任务逾期", "project:annual":"项目收益"
    }'::jsonb),
    -- cost
    ('erp', array['装配一线·电机','机加二组·齿轮','新品试制·控制板','华东工厂·线缆','总装车间·水泵','电气车间·配电柜',
                   '焊接班组·机架','注塑车间·端子','研发中心·样机','包装车间·纸箱','冲压车间·支架','维修中心·备件','委外加工·轴套'], 24600, '{
        "cost:order":"材料成本", "cost:request":"人工成本", "cost:execute":"制造费用",
        "cost:return":"退料冲减", "cost:quote":"委外成本", "cost:contract":"辅助生产费用",
        "cost:reconcile":"费用分配", "cost:payment":"在制品核算", "cost:plan":"成本计算",
        "cost:change":"成本调整", "cost:review":"归集检查", "cost:verify":"分摊复核",
        "cost:sign":"产量确认", "cost:transfer":"成本结转", "cost:exception":"成本异常",
        "cost:cancel":"差异处理", "cost:archive":"期末关账", "cost:visit":"还原计算",
        "cost:daily":"产品成本表", "cost:monthly":"部门费用表", "cost:detail":"工单成本明细",
        "cost:summary":"单位成本表", "cost:trend":"成本趋势", "cost:progress":"标准成本差异",
        "cost:quarter":"材料耗用分析", "cost:annual":"毛利分析"
    }'::jsonb, '{
        "cost:type":"成本项目", "cost:group":"成本中心", "cost:category":"核算对象",
        "cost:tag":"分配标准", "cost:partner":"核算组织", "cost:template":"成本模板",
        "cost:dictionary":"计价方法", "cost:owner":"费用要素"
    }'::jsonb),
    -- budget
    ('erp', array['总部年度办公费','研发中心样机试制','华东市场推广','智能仓储改造','生产设备更新','园区节能项目',
                   '信息系统运维','销售团队差旅','人力资源招聘','物流中心配送','质量体系认证','客户服务培训','海外展会筹备'], 164000, '{
        "budget:order":"年度预算", "budget:request":"预算申报", "budget:execute":"部门预算",
        "budget:return":"预算退回", "budget:quote":"预算测算", "budget:contract":"预算汇审",
        "budget:reconcile":"预算占用", "budget:payment":"预算释放", "budget:plan":"预算下达",
        "budget:change":"预算调整", "budget:review":"预算预审", "budget:verify":"预算复核",
        "budget:cancel":"预算冻结", "budget:archive":"预算结转", "budget:visit":"追加预算",
        "budget:daily":"预算余额", "budget:summary":"收支预算表", "budget:progress":"预算执行率"
    }'::jsonb, '{
        "budget:type":"预算科目", "budget:group":"预算组织", "budget:category":"预算项目",
        "budget:tag":"预算版本", "budget:partner":"责任中心", "budget:template":"编制模板",
        "budget:dictionary":"控制规则", "budget:owner":"归口部门", "budget:sign":"执行登记",
        "budget:transfer":"额度调拨", "budget:exception":"超支申请", "budget:monthly":"部门执行月报",
        "budget:detail":"占用明细", "budget:trend":"偏差分析", "budget:quarter":"滚动预测",
        "budget:annual":"年度决算"
    }'::jsonb),
    -- equipment
    ('erp', array['数控车床01号','空压机组02号','装配机器人03号','立体库堆垛机','冲床05号','激光切割机',
                   '涂装线烘箱','包装线输送机','冷却塔09号','车间配电柜','循环水泵','柴油发电机','注塑机13号'], 7900, '{
        "equipment:contract":"维保合同"
    }'::jsonb, '{
        "equipment:order":"设备台账", "equipment:request":"设备报修", "equipment:execute":"设备点检",
        "equipment:return":"备件退库", "equipment:quote":"设备巡检", "equipment:reconcile":"维修工单",
        "equipment:payment":"备件领用", "equipment:plan":"保养计划", "equipment:change":"设备改造",
        "equipment:type":"设备分类", "equipment:group":"机组档案", "equipment:category":"备件目录",
        "equipment:tag":"设备铭牌", "equipment:partner":"维保单位", "equipment:template":"点检模板",
        "equipment:dictionary":"故障代码", "equipment:owner":"维护班组", "equipment:review":"安装调试",
        "equipment:verify":"保养验收", "equipment:sign":"维修验收", "equipment:transfer":"设备移交",
        "equipment:exception":"故障登记", "equipment:cancel":"停机申请", "equipment:archive":"设备报废",
        "equipment:visit":"故障复盘", "equipment:daily":"运行日志", "equipment:monthly":"保养月报",
        "equipment:detail":"维修明细", "equipment:summary":"备件消耗", "equipment:trend":"故障趋势",
        "equipment:progress":"检修进度", "equipment:quarter":"设备完好率", "equipment:annual":"综合效率"
    }'::jsonb),
    -- retail
    ('erp', array['湖滨店·会员专场','中心店·春季新品','东城店·节日礼盒','西站店·通勤用品','江南店·家居系列','北街店·运动专区',
                   '开发区店·数码配件','南门店·开学季','滨江店·周末活动','新城店·团购','万象店·周年庆','河西店·清仓季','高新店·新品预售'], 450, '{
        "retail:order":"零售开单", "retail:request":"预订登记", "retail:execute":"门店收银",
        "retail:return":"退换货办理", "retail:quote":"价格查询", "retail:contract":"会员开卡",
        "retail:reconcile":"日结对账", "retail:payment":"会员充值", "retail:plan":"门店要货",
        "retail:change":"门店调价", "retail:verify":"优惠核销", "retail:daily":"营业日报",
        "retail:detail":"交易流水", "retail:summary":"客单价分析"
    }'::jsonb, '{
        "retail:type":"门店档案", "retail:group":"会员等级", "retail:category":"陈列分区",
        "retail:tag":"商品条码", "retail:partner":"导购档案", "retail:template":"小票模板",
        "retail:dictionary":"支付方式", "retail:owner":"收银班次", "retail:review":"促销审批",
        "retail:sign":"到店自提", "retail:transfer":"收银交班", "retail:exception":"差异登记",
        "retail:cancel":"订单作废", "retail:archive":"积分兑换", "retail:visit":"会员回访",
        "retail:monthly":"门店月报", "retail:trend":"客流趋势", "retail:progress":"销售目标达成",
        "retail:quarter":"会员复购", "retail:annual":"畅销排行"
    }'::jsonb),
    -- settle
    ('erp', array['华茂工业·设备款','新锐机械·备件款','远航运输·运费','启程办公·耗材费','嘉禾电子·材料款','瑞达机电·维修款',
                   '明远物业·管理费','联创智能·项目款','正德检测·服务费','盛达租赁·租金','广源印务·印刷费','蓝海仪器·校准费','新城建设·工程款'], 31700, '{
        "settle:order":"结算单", "settle:request":"结算申请", "settle:execute":"收款核销",
        "settle:return":"退款处理", "settle:quote":"结算试算", "settle:contract":"结算协议",
        "settle:reconcile":"客商对账", "settle:payment":"付款核销", "settle:plan":"收付计划",
        "settle:change":"结算调整", "settle:template":"对账模板", "settle:owner":"收款账户",
        "settle:review":"发票登记", "settle:verify":"发票验真", "settle:sign":"收票确认",
        "settle:transfer":"票据背书", "settle:exception":"差异调账", "settle:cancel":"发票红冲",
        "settle:archive":"票据归档", "settle:visit":"逾期催收", "settle:daily":"资金流水",
        "settle:monthly":"结算月报", "settle:detail":"核销明细", "settle:summary":"未清账款",
        "settle:trend":"应收账龄", "settle:progress":"回款进度", "settle:quarter":"到期票据",
        "settle:annual":"往来余额"
    }'::jsonb, '{
        "settle:type":"结算方式", "settle:group":"账户分组", "settle:category":"费用项目",
        "settle:tag":"账期规则", "settle:partner":"往来单位", "settle:dictionary":"币种设置"
    }'::jsonb),
    -- customer
    ('erp', array['嘉禾电子','新锐机械','华茂工业','瑞丰制造','鼎盛科技','中恒物流',
                   '安达电气','德川机电','联创智能','星辰汽车','东林装备','和信仪表','启航设备'], 42600, '{
        "customer:quote":"商机报价", "customer:contract":"意向协议"
    }'::jsonb, '{
        "customer:order":"销售线索", "customer:request":"客户报备", "customer:execute":"商机跟进",
        "customer:return":"线索回收", "customer:reconcile":"客户档案", "customer:payment":"客户认领",
        "customer:plan":"拜访计划", "customer:change":"客户转移", "customer:type":"客户类型",
        "customer:group":"客户分级", "customer:category":"行业分类", "customer:tag":"客户标签",
        "customer:partner":"联系人档案", "customer:template":"跟进模板", "customer:dictionary":"线索来源",
        "customer:owner":"客户负责人", "customer:review":"资信评估", "customer:verify":"授信复核",
        "customer:sign":"拜访签到", "customer:transfer":"客户交接", "customer:exception":"客户投诉",
        "customer:cancel":"合作终止", "customer:archive":"沉睡客户激活", "customer:visit":"客户回访",
        "customer:daily":"新增客户统计", "customer:monthly":"跟进月报", "customer:detail":"拜访记录",
        "customer:summary":"商机漏斗", "customer:trend":"转化趋势", "customer:progress":"商机阶段",
        "customer:quarter":"客户流失分析", "customer:annual":"客户价值"
    }'::jsonb),
    -- service
    ('erp', array['华东站·电机异响','南区站·电源故障','西区站·仪表校准','北区站·阀门渗漏','苏州站·现场调试','杭州站·控制器升级',
                   '南京站·滤芯更换','成都站·电缆检修','宁波站·设备移机','武汉站·系统巡检','长沙站·零件补发','厦门站·安装指导','天津站·传感器故障'], 1450, '{
        "service:quote":"维修报价", "service:contract":"服务协议", "service:payment":"维修收费",
        "service:dictionary":"配件价格"
    }'::jsonb, '{
        "service:order":"售后工单", "service:request":"报修申请", "service:execute":"上门服务",
        "service:return":"退换货申请", "service:reconcile":"服务派单", "service:plan":"预约排班",
        "service:change":"工单改派", "service:type":"服务类型", "service:group":"服务网点",
        "service:category":"故障分类", "service:tag":"保修政策", "service:partner":"服务商档案",
        "service:template":"工单模板", "service:owner":"工程师档案", "service:review":"故障诊断",
        "service:verify":"维修复核", "service:sign":"客户验收", "service:transfer":"备件交接",
        "service:exception":"服务升级", "service:cancel":"工单取消", "service:archive":"工单归档",
        "service:visit":"满意度回访", "service:daily":"工单日报", "service:monthly":"服务月报",
        "service:detail":"维修明细", "service:summary":"服务费用", "service:trend":"响应时长",
        "service:progress":"工单进度", "service:quarter":"一次修复率", "service:annual":"满意度分析"
    }'::jsonb),
    -- data
    ('erp', array['工业轴承系列','数控刀具系列','电气元件目录','铝合金型材','传动组件系列','生产辅料目录',
                   '永磁电机系列','液压元件目录','包装耗材系列','检测仪器目录','低压电器系列','办公设备目录','标准紧固件'], 650, '{
        "data:quote":"价格主档"
    }'::jsonb, '{
        "data:order":"物料档案", "data:request":"建档申请", "data:execute":"批量导入",
        "data:return":"物料停用", "data:contract":"产品结构", "data:reconcile":"重复数据检查",
        "data:payment":"编码分配", "data:plan":"数据发布", "data:change":"变更申请",
        "data:type":"物料类型", "data:group":"物料分组", "data:category":"分类体系",
        "data:tag":"规格属性", "data:partner":"业务伙伴", "data:template":"导入模板",
        "data:dictionary":"计量单位", "data:owner":"数据责任人", "data:review":"数据校验",
        "data:verify":"建档复核", "data:sign":"下发确认", "data:transfer":"组织分配",
        "data:exception":"冲突处理", "data:cancel":"发布撤回", "data:archive":"版本归档",
        "data:visit":"数据同步", "data:daily":"质量看板", "data:monthly":"维护月报",
        "data:detail":"修改明细", "data:summary":"完整性统计", "data:trend":"数据增长趋势",
        "data:progress":"同步进度", "data:quarter":"编码使用率", "data:annual":"数据血缘"
    }'::jsonb),
    -- office
    ('oa', array['客户现场差旅','展会布置','项目组会议','新员工培训','园区网络维护','设备检测',
                   '供应商考察','样品寄送','办公耗材','研发资料采购','商务接待','外地巡检','年度审计'], 1250, '{
        "office:expense":"费用报销", "office:quote":"借款申请", "office:reconcile":"借款核销",
        "office:payment":"对公付款", "office:plan":"费用预申请", "office:type":"费用科目",
        "office:detail":"报销明细", "office:summary":"费用分摊"
    }'::jsonb, '{}'::jsonb),
    -- supplies
    ('oa', array['财务部·档案盒12个','研发部·白板笔20支','前台·访客证50张','会议室·投影仪1台','项目组·插线板6个','采购部·计算器3台',
                   '人事部·文件夹30个','客服部·耳机8副','市场部·展架4套','运营部·打印纸10包','法务部·碎纸机1台','车间·记录本40本','行政部·硒鼓5盒'], 360, '{
        "office:contract":"用品申购"
    }'::jsonb, '{
        "office:request":"用品领用", "office:change":"用品退还", "office:sign":"领用签收",
        "office:group":"用品目录", "office:owner":"库存台账", "office:daily":"缺货提醒",
        "office:monthly":"领用月报"
    }'::jsonb),
    -- seal
    ('oa', array['项目投标书·公章','采购协议·合同章','银行询证函·财务章','在职证明·人事章','设备租赁合同·合同章','园区备案表·公章',
                   '资质年审·公章','付款委托书·财务章','服务协议·合同章','培训证明·人事章','授权函·公章','保函申请·财务章','供货合同·合同章'], 0, '{}'::jsonb, '{
        "office:execute":"用印申请", "office:review":"用印审批", "office:verify":"盖章登记",
        "office:transfer":"印章外借", "office:cancel":"印章归还", "office:category":"印章档案",
        "office:template":"授权委托书", "office:archive":"用印存档"
    }'::jsonb),
    -- visitor
    ('oa', array['锐达机电·陈工·样机调试','蓝海仪器·林女士·校验','远航物流·赵经理·洽谈','信达审计·何先生·年审','星云科技·刘工·项目验收','宏远包装·周经理·送样',
                   '云启咨询·吴老师·培训','盛达租赁·郑先生·交付','恒信轴承·钱工·技术交流','明远物业·蒋女士·巡检','正德检测·苏工·质检','新锐机械·王总·参观','嘉禾电子·唐经理·签约'], 0, '{}'::jsonb, '{
        "office:return":"访客登记", "office:partner":"访客预约", "office:tag":"通行证发放",
        "office:exception":"访客签离", "office:dictionary":"接待标准", "office:visit":"访客回访",
        "office:trend":"来访统计", "office:progress":"预约日历"
    }'::jsonb),
    -- hr
    ('oa', array['周宁·采购专员','孙悦·财务分析师','王晨·软件工程师','吴桐·产品经理','赵欣·客户经理','陈林·行政助理',
                   '林帆·销售顾问','刘畅·质量工程师','郑敏·运营专员','蒋南·项目经理','许晴·人事专员','方远·仓库主管','徐洋·设计师'], 0, '{}'::jsonb, '{
        "hr:order":"员工档案", "hr:request":"入职申请", "hr:execute":"入职办理",
        "hr:return":"试用期评估", "hr:quote":"转正申请", "hr:contract":"劳动合同",
        "hr:reconcile":"岗位调动", "hr:payment":"离职申请", "hr:plan":"编制计划",
        "hr:change":"人事变更", "hr:type":"部门设置", "hr:group":"岗位体系",
        "hr:category":"职级序列", "hr:tag":"技能标签", "hr:partner":"紧急联系人",
        "hr:template":"证明模板", "hr:dictionary":"用工类型", "hr:owner":"汇报关系",
        "hr:review":"合同续签", "hr:verify":"资格复审", "hr:sign":"证明开具",
        "hr:transfer":"离职交接", "hr:exception":"员工申诉", "hr:cancel":"返聘申请",
        "hr:archive":"人事归档", "hr:visit":"离职访谈", "hr:daily":"在职花名册",
        "hr:monthly":"人员月报", "hr:detail":"异动明细", "hr:summary":"编制使用率",
        "hr:trend":"流动趋势", "hr:progress":"合同到期提醒"
    }'::jsonb),
    -- attendance
    ('oa', array['周宁·周一上午','孙悦·月底结账','王晨·周末值班','吴桐·产品发布','赵欣·客户现场','陈林·节假日值班',
                   '林帆·异地驻点','刘畅·夜班交接','郑敏·周五下午','蒋南·项目驻场','许晴·调休半天','方远·仓库盘点','徐洋·外出采风'], 0, '{}'::jsonb, '{
        "attendance:order":"请假申请", "attendance:request":"加班申请", "attendance:execute":"外勤打卡",
        "attendance:return":"销假申请", "attendance:quote":"补卡申请", "attendance:contract":"调休申请",
        "attendance:reconcile":"我的班表", "attendance:payment":"换班申请", "attendance:plan":"月度排班",
        "attendance:change":"班次调整", "attendance:type":"假期类型", "attendance:group":"考勤组",
        "attendance:category":"工作日历", "attendance:tag":"打卡地点", "attendance:partner":"考勤设备",
        "attendance:template":"排班模板", "attendance:dictionary":"班次设置", "attendance:owner":"考勤负责人",
        "attendance:review":"假期审批", "attendance:verify":"加班核定", "attendance:sign":"工时确认",
        "attendance:transfer":"假期结转", "attendance:exception":"异常申诉", "attendance:cancel":"假期撤销",
        "attendance:archive":"月度封账", "attendance:visit":"年假额度", "attendance:daily":"考勤日报",
        "attendance:monthly":"出勤月报", "attendance:detail":"打卡明细", "attendance:summary":"假期余额",
        "attendance:trend":"迟到早退统计", "attendance:progress":"加班汇总"
    }'::jsonb),
    -- meeting
    ('oa', array['一季度经营分析','新品发布评审','供应商协调会','月度安全例会','研发项目复盘','客户交付评审',
                   '年度预算讨论','财务审计沟通','智能仓储方案评审','市场活动筹备','技术分享会','质量问题专题会','新员工座谈会'], 0, '{}'::jsonb, '{
        "meeting:order":"会议预约", "meeting:request":"会议室预订", "meeting:execute":"会议邀请",
        "meeting:return":"取消会议", "meeting:quote":"议题征集", "meeting:contract":"议程编排",
        "meeting:reconcile":"参会回执", "meeting:payment":"设备申请", "meeting:plan":"会场布置",
        "meeting:change":"会议改期", "meeting:type":"会议类型", "meeting:group":"会议室档案",
        "meeting:category":"会议设备", "meeting:tag":"座位图", "meeting:partner":"常用参会人",
        "meeting:template":"纪要模板", "meeting:dictionary":"预订规则", "meeting:owner":"会务人员",
        "meeting:review":"议题审核", "meeting:verify":"会议材料", "meeting:sign":"会议签到",
        "meeting:transfer":"会议纪要", "meeting:exception":"决议登记", "meeting:cancel":"行动项分派",
        "meeting:archive":"资料归档", "meeting:visit":"会议反馈", "meeting:daily":"会议日历",
        "meeting:monthly":"会议月报", "meeting:detail":"参会明细", "meeting:summary":"会议室使用率",
        "meeting:trend":"会议时长统计", "meeting:progress":"督办进度"
    }'::jsonb),
    -- travel
    ('oa', array['上海·客户回访','苏州·供应商考察','广州·行业展会','成都·项目验收','宁波·现场巡检','南京·技术培训',
                   '天津·渠道签约','合肥·设备调试','青岛·工厂参观','长沙·产品路演','厦门·区域会议','武汉·仓库盘点','深圳·售后支持'], 1850, '{
        "travel:quote":"机票比价", "travel:contract":"酒店预订", "travel:reconcile":"行程对账",
        "travel:payment":"差旅预支", "travel:plan":"出行计划", "travel:change":"改签申请",
        "travel:dictionary":"补贴标准", "travel:monthly":"差旅月报", "travel:detail":"差旅费用明细",
        "travel:progress":"差旅预算执行"
    }'::jsonb, '{
        "travel:order":"出差申请", "travel:request":"行程预订", "travel:execute":"出差备案",
        "travel:return":"行程退订", "travel:type":"出行方式", "travel:group":"城市分级",
        "travel:category":"住宿标准", "travel:tag":"交通标准", "travel:partner":"协议酒店",
        "travel:template":"行程模板", "travel:owner":"出行人档案", "travel:review":"出差审批",
        "travel:verify":"超标复核", "travel:sign":"到达签到", "travel:transfer":"行程移交",
        "travel:exception":"行程异常", "travel:cancel":"出差取消", "travel:archive":"出差报告",
        "travel:visit":"差旅评价", "travel:daily":"在途人员", "travel:summary":"人均差旅成本",
        "travel:trend":"节约分析"
    }'::jsonb),
    -- document
    ('oa', array['年度工作计划通知','差旅管理办法修订','园区施工告知函','假期值班安排','采购流程调整通知','档案管理规定',
                   '安全生产责任书','新项目立项批复','供应商评审通报','绩效考核实施细则','财务结算通知','员工培训方案','会议室使用规定'], 0, '{}'::jsonb, '{
        "document:order":"发文拟稿", "document:request":"发文申请", "document:execute":"联合会签",
        "document:return":"退稿修改", "document:quote":"文号申请", "document:contract":"正式签发",
        "document:reconcile":"收文登记", "document:payment":"收文分发", "document:plan":"拟办意见",
        "document:change":"公文转办", "document:type":"公文类型", "document:group":"发文机关",
        "document:category":"密级设置", "document:tag":"紧急程度", "document:partner":"收文单位",
        "document:template":"公文模板", "document:dictionary":"编号规则", "document:owner":"核稿人员",
        "document:review":"公文核稿", "document:verify":"签发复核", "document:sign":"公文签收",
        "document:transfer":"公文传阅", "document:exception":"催办提醒", "document:cancel":"公文撤回",
        "document:archive":"公文归档", "document:visit":"办结反馈", "document:daily":"待办公文",
        "document:monthly":"收发月报", "document:detail":"传阅明细", "document:summary":"办结统计",
        "document:trend":"超期分布", "document:progress":"督办跟踪"
    }'::jsonb),
    -- archive
    ('oa', array['采购合同卷','审计工作底稿','年度会计凭证','技术设计图纸','工程验收资料','员工培训记录',
                   '专利申请材料','设备维修记录','董事会会议纪要','供应商资质卷','质量体系文件','投标项目资料','固定资产清册'], 0, '{}'::jsonb, '{
        "archive:order":"档案登记", "archive:request":"归档申请", "archive:execute":"档案整理",
        "archive:return":"退回补正", "archive:quote":"档案鉴定", "archive:contract":"电子归档",
        "archive:reconcile":"档案检索", "archive:payment":"借阅申请", "archive:plan":"续借申请",
        "archive:change":"归还登记", "archive:type":"档案门类", "archive:group":"全宗管理",
        "archive:category":"案卷目录", "archive:tag":"密级标识", "archive:partner":"库房架位",
        "archive:template":"著录模板", "archive:dictionary":"保管期限", "archive:owner":"档案管理员",
        "archive:review":"归档审核", "archive:verify":"档案复核", "archive:sign":"接收确认",
        "archive:transfer":"档案移交", "archive:exception":"遗失登记", "archive:cancel":"销毁申请",
        "archive:archive":"数字化加工", "archive:visit":"库存清点", "archive:daily":"到期提醒",
        "archive:monthly":"归档月报", "archive:detail":"借阅明细", "archive:summary":"馆藏汇总",
        "archive:trend":"利用率分析", "archive:progress":"数字化进度"
    }'::jsonb),
    -- train
    ('oa', array['新员工入职培训','项目管理实务','采购谈判技巧','成本核算基础','职场沟通训练','仓储管理实务',
                   '质量体系内审','数据分析入门','客户服务规范','设备操作规范','消防安全知识','合同风险管理','领导力工作坊'], 1250, '{
        "train:contract":"培训协议"
    }'::jsonb, '{
        "train:order":"培训需求", "train:request":"参训申请", "train:execute":"开班登记",
        "train:return":"退训申请", "train:quote":"课程报名", "train:reconcile":"我的课程",
        "train:payment":"在线考试", "train:plan":"学习计划", "train:change":"培训调班",
        "train:type":"课程分类", "train:group":"培训班级", "train:category":"课程目录",
        "train:tag":"题库管理", "train:partner":"培训机构", "train:template":"证书模板",
        "train:dictionary":"学分规则", "train:owner":"讲师档案", "train:review":"报名审核",
        "train:verify":"成绩复核", "train:sign":"培训签到", "train:transfer":"课件分发",
        "train:exception":"缺席登记", "train:cancel":"补考申请", "train:archive":"培训证书",
        "train:visit":"课程评价", "train:daily":"学习记录", "train:monthly":"培训月报",
        "train:detail":"学分明细", "train:summary":"成绩汇总", "train:trend":"培训覆盖率",
        "train:progress":"课程完成率"
    }'::jsonb),
    -- vehicle
    ('oa', array['一号商务车·机场接送','二号轿车·客户拜访','园区班车·通勤','三号货车·样品配送','四号商务车·展会保障','五号轿车·外地出差',
                   '六号客车·培训接送','七号货车·设备搬运','八号商务车·现场巡检','九号轿车·市内办事','十号客车·团建接送','长租车辆·项目驻场','临时租车·供应商接待'], 780, '{
        "vehicle:quote":"租车询价", "vehicle:contract":"租车合同", "vehicle:reconcile":"油卡对账",
        "vehicle:payment":"过路费登记", "vehicle:plan":"保养预约", "vehicle:change":"维修申请"
    }'::jsonb, '{
        "vehicle:order":"公务用车", "vehicle:request":"长途用车", "vehicle:execute":"派车登记",
        "vehicle:return":"还车登记", "vehicle:type":"车辆档案", "vehicle:group":"车队分组",
        "vehicle:category":"停车位", "vehicle:tag":"通行证", "vehicle:partner":"维修网点",
        "vehicle:template":"检查表模板", "vehicle:dictionary":"用车标准", "vehicle:owner":"驾驶员档案",
        "vehicle:review":"用车审批", "vehicle:verify":"出车检查", "vehicle:sign":"取车确认",
        "vehicle:transfer":"车辆交接", "vehicle:exception":"事故登记", "vehicle:cancel":"用车取消",
        "vehicle:archive":"违章处理", "vehicle:visit":"服务评价", "vehicle:daily":"派车日历",
        "vehicle:monthly":"车辆月报", "vehicle:detail":"行驶明细", "vehicle:summary":"油耗统计",
        "vehicle:trend":"费用趋势", "vehicle:progress":"年检提醒"
    }'::jsonb),
    -- facility
    ('oa', array['总部大楼·中央空调','研发楼·门禁系统','培训中心·投影设备','华东仓·卷帘门','员工食堂·排风系统','南区园区·照明设施',
                   '行政楼·办公家具','生产车间·配电箱','会议中心·音响系统','员工宿舍·供水设施','地下车库·充电桩','物业中心·监控设备','客服楼·网络布线'], 420, '{
        "facility:quote":"维修估价", "facility:contract":"物业合同"
    }'::jsonb, '{
        "facility:order":"物业报修", "facility:request":"维修派单", "facility:execute":"完工登记",
        "facility:return":"返修申请", "facility:reconcile":"工位申请", "facility:payment":"办公室搬迁",
        "facility:plan":"保洁预约", "facility:change":"门禁变更", "facility:type":"楼栋信息",
        "facility:group":"区域划分", "facility:category":"设施清单", "facility:tag":"工位分布",
        "facility:partner":"服务商名录", "facility:template":"巡查模板", "facility:dictionary":"维修类别",
        "facility:owner":"值班安排", "facility:review":"安全巡检", "facility:verify":"消防检查",
        "facility:sign":"维修验收", "facility:transfer":"钥匙交接", "facility:exception":"隐患上报",
        "facility:cancel":"隐患整改", "facility:archive":"水电抄表", "facility:visit":"服务回访",
        "facility:daily":"值班日志", "facility:monthly":"物业月报", "facility:detail":"工单明细",
        "facility:summary":"设施完好率", "facility:trend":"能耗趋势", "facility:progress":"工单完成率"
    }'::jsonb)
) as c(app,topics,price,priced,plain)
cross join lateral jsonb_each_text(c.priced || c.plain) menu
where c.app='${app}';

-- 保留已有专用表单和已录入数据的通用表单。新增模板只对涉及金额的业务显示金额字段。
insert into document_template(resource,title_label,amount_label,example)
select s.resource, s.label||'摘要', case when s.base_amount>0 then '金额' end,
       s.topics[1]||' · '||s.label
from seed_menu s
where not exists (select from document d where d.resource=s.resource)
on conflict (resource) do nothing;

-- 三位登录用户各有两条待审核、一条通过、一条驳回。业务一组另有一条待审核，
-- 用于比较本部门与部门树。成员、部门编号对应权限中心 V1 中的 sys_member。
with menus as (
    select s.*,row_number() over (order by s.resource) as menu_no
    from seed_menu s
), authors as (
    select t.tenant, t.tenant+a.delta as org, a.subject, a.author, a.slot
    from generate_series(1,3) t(tenant)
    cross join lateral (values
        (3, '00000000-0000-4000-8000-000000000101', '张三', 1),
        (6, '00000000-0000-4000-8000-000000000102', '李四', 2),
        (0, '00000000-0000-4000-8000-000000000103', '权限管理员', 3),
        (12, 'staff-'||(1044+t.tenant), '员工 '||(1044+t.tenant), 4)
    ) a(delta,subject,author,slot)
), samples as (
    select a.*,s.resource,s.label,s.topics,st.status,
           case when f.resource is not null and f.amount_label is null then 0 else s.base_amount end as price,
           (a.slot-1)*4+st.seq as n,
           s.menu_no
    from menus s left join document_template f using(resource)
    cross join authors a
    cross join (values (1,'OPEN'),(2,'APPROVED'),(3,'REJECTED'),(4,'OPEN')) st(seq,status)
    where a.slot<>4 or st.seq=1
), records as (
    select tenant,org,resource,subject,author,status,n,
           topics[1+(n+menu_no+tenant*3)%13]||' · '||label as title,
           round(price*(35+(n*23+menu_no*7+tenant*11)%150)/100.0,2) as amount
    from samples
)
insert into document(tenant,org,resource,subject,author,title,amount,status,reviewer,version)
select tenant,org,resource,subject,author,title,amount,status,
       case when status='OPEN' then null when author='权限管理员' then '张三' else '权限管理员' end,
       case when status='OPEN' then 1 else 2 end
from records r
where not exists (select from document d where d.tenant=r.tenant and d.resource=r.resource
                    and d.subject=r.subject and d.title=r.title)
order by resource,tenant,n;
