# 用户注册与失败补偿

项目现行注册指南及分阶段实际测试记录统一维护于 [用户注册指南.md](用户注册指南.md)。

Keycloak 26.8.4 隔离验收：

```bash
bash scripts/test-registration-matrix.sh
```

必须使用独立实验环境、新卷和合成数据；不得用现有数据库或 Realm 验收。是否通过以本次实际退出码与日志为准。
