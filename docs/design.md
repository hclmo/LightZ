# 从线装书到课表：Compose 设计规范

以 [Smartisan UI Skill](https://github.com/lemonteaau/smartisan-ui-skill/tree/3472aac44a30f150b078a3d007f1d09d7865ba87) 为基准。用 Jetpack Compose 原生实现，不嵌入网页、不引入 Flutter，也不直接套用 Material 默认外观。

## 视觉层次

- [Logo 母版](assets/lightz.png) 是 1536 × 1536 的透明 PNG。保留蓝色线装书、米白题签与红书签，红色只作插画细节和风险提示。制作 Android 自适应图标时另出前景、背景和单色层，检查圆形与圆角方形裁切，不覆盖母版。
- 「今天」中间标题为日期，左右分别为教学周和刷新。首张卡片先显示课程名，下一行突出时间和教室；书签形标记指向当前或下一节。余下课程按时间分组，不重复首卡。已下课和无课用文字区分。
- 「课表」顶栏居中显示周次，切周时保留星期与节次栏。课程块用浅灰蓝层次，当前课增加标记与文字。周末有课不隐藏，同节冲突显示数量，不用颜色作为唯一线索。
- 「功能」「我的」使用分组白卡，标题置于卡片外。网络状态、最后同步时间和恢复操作保持可见，重要错误不只用短暂浮层。

## 首批 Compose 组件

按上游 [tokens](https://github.com/lemonteaau/smartisan-ui-skill/blob/3472aac44a30f150b078a3d007f1d09d7865ba87/assets/tokens.json)、[组件](https://github.com/lemonteaau/smartisan-ui-skill/blob/3472aac44a30f150b078a3d007f1d09d7865ba87/references/components.md) 与 [真机交互](https://github.com/lemonteaau/smartisan-ui-skill/blob/3472aac44a30f150b078a3d007f1d09d7865ba87/references/device-behavior.md) 建立 `LightZTheme`。外观以组件截图校对，交互以真机规范为准。

| 组件 | 约束 |
| --- | --- |
| 主题 | 6dp 间距网格、12dp 页边距，页面底 `#F5F5F5`，正文 `#333333`，标题 `#636363`，蓝色为唯一交互强调色 |
| 标题栏、底栏 | 48dp 标题栏，16sp 粗体绝对居中，下缘渐隐阴影；54dp 底栏选中项变蓝，图标配文字 |
| 分组卡与列表行 | 白底、10dp 圆角、0.8dp `#E2E2E2` 描边和轻投影；行高至少 60dp，末行不画分隔线 |
| 主按钮 | 蓝色纵向渐变 `#5B87EB → #5883EB`，细描边与短投影；按下变 `#4772E6`，禁用态不可点击 |
| 周次选择、课程详情 | 分段选中态内凹；详情从底部展开，读出周次、节次、地点，缺失字段明确写「待定」 |

按压不使用默认水波纹。按钮即时反馈，短按保持至少 64ms；列表延迟约 100ms 变蓝，滚动则取消。详情页横推约 300ms，返回约 270ms，尊重系统减少动效设置。

优先保证可读性：触控目标至少 48dp，使用系统字体与 `sp`，对比度不足时调整文字或底色。在 360dp、432dp 宽度与大字体下检查长课名、周末课程和同节冲突；周表另提供可朗读的按日列表。预览与截图只用合成内容。
