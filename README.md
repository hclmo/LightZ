<p align="center">
  <img src="docs/assets/lightz.png" width="144" alt="郑在轻工：蓝色线装书与红书签">
</p>

# 郑在轻工 · LightZ

面向郑州轻工业大学学生的非官方 Android 校园助手。打开就能知道下一节课在哪儿，断网也能看上次同步的课表。

**当前阶段：规划。** 以 ZZULIpocket 为完整功能迁移基线，首版先打通课表和自定义日程。尚无可安装版本，未接入真实教务数据。

| 仓库 | 职责 |
| --- | --- |
| LightZ（本仓库） | Kotlin + Jetpack Compose，负责交互、导航、权限、系统跳转与桌面组件渲染。 |
| [LightZ-core](https://github.com/hclmo/LightZ-core) | KMP 业务与数据层，负责接入、同步、离线存储策略、日程计算、教务与校园服务。可选 Android 制品提供设备存储和调度。 |

App 单向引用 SDK 的版本化制品。两个仓库独立构建，不复制源码，不要求同时检出。

- [产品范围、接入决策与里程碑](docs/plan.md)
- [ZZULIpocket 全量迁移清单（Core）](https://github.com/hclmo/LightZ-core/blob/main/docs/pocket-migration.md)
- [Smartisan 风格的 Compose 设计规范](docs/design.md)
- [Agent 协作与隐私要求](AGENTS.md)
- [学校 WebVPN 使用说明](https://ic.zzuli.edu.cn/2022/0104/c14804a335191/page.htm)

## 致谢

- [kelejichiya/ZZULIpocket（泥轻助手）](https://github.com/kelejichiya/ZZULIpocket)：轻大课表、今日课程与教务查询的使用场景。
- [ShiYioo/zzuli-caslogin-sdk](https://github.com/ShiYioo/zzuli-caslogin-sdk)：统一身份认证、单点登录与 Kotlin API 的职责划分。
- [zeife4/zzuli-grade-monitor](https://github.com/zeife4/zzuli-grade-monitor)：校外 WebVPN 与成绩变化提醒场景。
- [lemonteaau/smartisan-ui-skill](https://github.com/lemonteaau/smartisan-ui-skill)：轻拟物组件与交互规范。原设计 [Smartisan OS UI Kit (Unofficial)](https://www.figma.com/community/file/1419385240874679870) 由 Paix Chan 制作，采用 [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/)；本项目规划将其适配为 Compose 组件。
- ChillEast：仅参考 App 内功能分类，不沿用代码、界面或服务实现。

ZZULIpocket 是 Core 的迁移基线，App 不直接引用其源码。后续复用代码或资源前需单独核对许可并保留相应声明，不代表官方合作。
