-- 每个业务库只装入自己的表单示例，按稳定的菜单权限码匹配。
create table document_template(
    resource text primary key, title_label text not null, amount_label text, example text not null
);

insert into document_template(resource,title_label,amount_label,example)
select resource,label,money,example from (values
    ('office:expense',  '报销事由',    '报销金额', '华东客户现场支持差旅费'),
    ('office:quote',    '借款用途',    '借款金额', '展会现场备用金'),
    ('office:reconcile','核销事由',    '核销金额', '年度供应商大会备用金核销'),
    ('office:payment',  '收款方及用途', '付款金额', '明远物业 · 园区物业费'),
    ('office:plan',     '申请事由',    '预算金额', '新员工培训场地租用'),
    ('office:request',  '领用物品及数量', null, '生产部 · A4 打印纸 5 包'),
    ('office:contract', '申购物品及数量', '预计金额', '会议室 · 无线投屏器 2 套'),
    ('office:change',   '退还物品及数量', null, '项目组 · 便携投影仪 1 台'),
    ('office:execute',  '用印文件及印章', null, '框架采购协议 · 合同专用章 · 2 份'),
    ('office:return',   '访客及来访事由', null, '恒远科技 · 陈先生 · 项目验收'),
    ('purchase:order',    '订单名称',    '订单金额', '装配车间减速机采购'),
    ('purchase:request',  '采购需求',    '预算金额', '实验室手持测温仪 8 台'),
    ('purchase:execute',  '入库物料',    '入库金额', '华东仓 · 工业轴承 200 套'),
    ('purchase:return',   '退货物料及原因','退货金额', '连接线 12 条 · 规格不符'),
    ('purchase:quote',    '询价标的',    '目标金额', '自动化产线传感器年度询价'),
    ('purchase:contract', '合同名称',    '合同金额', '数控刀具年度供货合同'),
    ('purchase:reconcile','供方及对账期间','对账金额', '锐达机电 · 11 月零件对账'),
    ('purchase:payment',  '付款事由',    '付款金额', '恒远科技 · 设备验收尾款'),
    ('purchase:plan',     '计划名称',    '计划金额', '下一季度生产辅料采购计划'),
    ('purchase:change',   '变更内容',    '变更后金额', '装配工位改造 · 增订工具车'),
    ('stock:receipt',     '入库摘要',    '入库金额', '中心仓 · 低压断路器到货'),
    ('stock:request',     '出库摘要',    '出库金额', '二号车间 · 领用线缆 4 卷'),
    ('stock:execute',     '盘点范围',    null, '研发备件仓 · 季度盘点'),
    ('stock:return',      '调出仓及调入仓',null, '中心仓 → 华东仓 · 托盘 50 个'),
    ('stock:quote',       '调整原因',    null, '库位复核 · 标签纸实存差异'),
    ('stock:contract',    '冻结物料及原因',null, '液压阀 30 件 · 来料待检'),
    ('stock:reconcile',   '解冻物料及原因',null, '电机 6 台 · 复检合格'),
    ('stock:payment',     '报损物料及原因','损失金额', '周转箱 5 个 · 搬运破损'),
    ('stock:plan',        '物料及库存下限',null, '防护手套 · 最低库存 200 双'),
    ('stock:change',      '物料与批次',  null, '润滑油 · 批次号更正')
) as sample(resource,label,money,example)
where split_part(resource,':',1) = any(case when '${app}'='erp' then array['purchase','stock'] else array['office'] end);

-- 已有单据的菜单不补样例，每个新场景在原有数据范围内演示不同申请人。
insert into document(tenant,org,resource,subject,author,title,amount)
select tenant_id,tenant_id+case person when 1 then 3 else 6 end,t.resource,
       '00000000-0000-4000-8000-00000000010'||person,
       case person when 1 then '张三' else '李四' end,
       case person when 1 then t.example else other_title end,
       case person when 1 then amount_a else amount_b end
from document_template t join (values
    ('office:quote',     '客户培训临时周转金', 3000, 1200),
    ('office:reconcile', '外地巡检借款核销', 4600, 1600),
    ('office:payment',   '天海通信 · 专线服务费', 16800, 3500),
    ('office:plan',      '供应商考察差旅预算', 2500, 3200),
    ('office:request',   '财务部 · 档案盒 12 个', 0, 0),
    ('office:contract',  '财务室 · 碎纸机 1 台', 1800, 690),
    ('office:change',    '财务部 · 备用键盘 2 个', 0, 0),
    ('office:execute',   '银行询证函 · 财务专用章 · 1 份', 0, 0),
    ('office:return',    '致远会计师事务所 · 王女士 · 年审对接', 0, 0),
    ('purchase:request',  '财务部高速扫描仪 1 台', 4800, 2600),
    ('purchase:execute',  '中心仓 · 热敏纸 50 箱', 16800, 4600),
    ('purchase:return',   '票据打印机 1 台 · 到货破损', 360, 2180),
    ('purchase:quote',    '财务共享中心扫描设备询价', 35000, 5600),
    ('purchase:contract', '办公设备维保服务合同', 126000, 8500),
    ('purchase:reconcile','启明办公 · 10 月耗材对账', 35840, 1320),
    ('purchase:payment',  '启明办公 · 打印耗材月结', 14800, 1320),
    ('purchase:plan',     '会计档案整理用品采购计划', 85000, 2600),
    ('purchase:change',   '财务软件服务 · 增加许可席位', 3400, 18600),
    ('stock:request',    '财务室 · 领用打印硒鼓 6 个', 1560, 900),
    ('stock:execute',    '南区周转仓 · 月末盘点', 0, 0),
    ('stock:return',     '华东仓 → 南区仓 · 标签纸 10 箱', 0, 0),
    ('stock:quote',      '退料复盘 · 账实差异', 0, 0),
    ('stock:contract',   '热敏纸 5 箱 · 包装受潮', 0, 0),
    ('stock:reconcile',  '墨盒 12 盒 · 质检放行', 0, 0),
    ('stock:payment',    '塑封膜 2 箱 · 浸水报损', 250, 120),
    ('stock:plan',       '打印硒鼓 · 最低库存 6 个', 0, 0),
    ('stock:change',     '封箱胶带 · 批次拆分', 0, 0)
) as examples(code,other_title,amount_a,amount_b) on t.resource=examples.code
cross join generate_series(1,3) tenant_id cross join generate_series(1,2) person
where not exists(select from document d where d.tenant=tenant_id and d.resource=t.resource);
