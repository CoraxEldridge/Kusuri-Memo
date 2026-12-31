# 芳沈手册界面

本目录基于 [Function-Manual 的原版 UI](https://github.com/inline-function/Function-Manual/tree/ba21ad9fe90e1804a6c91102261ac38ab4e336c2/app/src/main/java/com/fangshen/manual/ui) 移植。界面独立放在 classic 包，AppNav 按当前风格分派页面。

- 使用 Material 3 Expressive 和 Vico 2.0.3。为兼容当前 Compose 依赖，Material 3 采用 1.5.0-alpha14。
- 首页保留原版单加号、长按删除确认和点击图表轮换单位。Vico 读取共享的 48 小时采样结果，沿用五个半衰期过滤。
- 导航、ViewModel、数据库、药物目录、药代计算、时间线、备份及导入校验由 Kusuri Memo 提供。原版数据清理和写入代码不随界面移植。
- 经典设置增加切回 iOS 和深浅色选项。乙醇输入使用现有体积与酒精度换算。数据管理复用现有操作流程，经典页面使用原版顶栏和卡片。
