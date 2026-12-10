# 小趴菜 · Besto

把一道菜的完整工序记下来，下次照着做就行。

一个只做一件事的安卓菜谱 App：**食材清单 + 逐步工序（每步多久、这一步放什么、一张示意图）+ 成品照 + 整道菜备注**。没有社区、没有打卡、没有账号，所有数据都在本机，App 甚至不申请网络权限。

![platform](https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white)
![kotlin](https://img.shields.io/badge/Kotlin-2.0.20-7F52FF?logo=kotlin&logoColor=white)
![compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?logo=jetpackcompose&logoColor=white)
![minSdk](https://img.shields.io/badge/minSdk-26-02569B)
![version](https://img.shields.io/badge/version-1.0-orange)

---

## 为什么写这个

做菜最烦的不是不会做，是**上次做得挺好，这次想不起来当时怎么弄的**：肉腌了多久、料按什么顺序下、火候到哪一步转小。

备忘录和菜谱 App 大多只记「食材 + 步骤」两行字，真正要复现的时候不够用。小趴菜把一道菜拆成可复现的工序：每一步写清做什么、预计多久、这一步放哪些食材（可以只写这一步的用量）、有什么小贴士，还能配一张当时的图。做完存下来，下次打开详情页，勾着食材备料，从上往下照做。

## 截图

| 菜谱库 | 菜谱详情 | 分享长图 |
| :---: | :---: | :---: |
| <img src="docs/screenshots/01-列表.png" width="240" /> | <img src="docs/screenshots/02-详情.png" width="240" /> | <img src="docs/screenshots/09-分享卡片.png" width="220" /> |
| 搜索、分类筛选、收藏、排序 | 食材勾选 + 步骤时间轴 | 一键导出成一张竖版长图 |

| 录入步骤 | 步骤示意图 | 分类与备份 |
| :---: | :---: | :---: |
| <img src="docs/screenshots/06-编辑-步骤.png" width="240" /> | <img src="docs/screenshots/15-步骤图详情.png" width="240" /> | <img src="docs/screenshots/08-设置与备份.png" width="240" /> |
| 每步的耗时、本步放入、贴士、配图 | 详情页按 1.7:1 展示，点开全屏 | 分类顺序与首页显示都能改 |

## 功能

### 菜谱库

- 卡片列表：封面缩略图、菜名、一句话简介、分类 / 总耗时 / 食材数，收藏有角标
- 搜索：菜名、分类、简介、食材、步骤说明、补充说明全文匹配，多词 AND，列表内高亮命中；查询与语料都先做归一化（全角转半角、转小写、空白压缩），所以「土豆」和「土豆 」是同一个词
- 筛选：分类 chips + 只看收藏；排序支持最近编辑 / 添加时间 / 按菜名
- 搜索历史：默认不占首屏，点进搜索框才以浮层下拉出现，点其他任何位置或滑动列表自动收起；最多 10 条，点一下直接搜，可一键清空

### 详情页

- 食材按「主料 / 配料 / 调料 / 腌料」分组，可逐项勾选备料，顶部实时显示「已备 x / y」
- 步骤时间轴：序号 + 操作说明 + 本步预计耗时 + 「本步放入：xxx」+ 本步小贴士
- 每一步可以带一张示意图，点开全屏看
- 成品照画廊、整道菜的补充说明、创建与更新时间
- 右上角分享：把整道菜渲染成一张竖版长图，可保存到相册或调起系统分享（微信、QQ、邮件等）
- 编辑、删除（二次确认，会把成品照和步骤图一起清掉）

### 录入（四段式）

1. **基本信息**：菜名、分类、几人份、收藏、一句话简介、补充说明
2. **成品照**：从相册多选（一次最多 9 张），设封面，删图
3. **食材**：分组 + 名称 + 用量 + 处理备注，卡片式增删
4. **步骤**：上下移动 / 删除、操作说明、分与秒的预计耗时、勾选本步放入的食材（可单独填这一步的用量）、小贴士、一张示意图

校验：菜名必填、至少一条步骤、步骤说明不能空；有改动时返回会先问「放弃这次编辑？」。

### 分类

分类不是写死的枚举，而是一份可维护的清单，在设置页里：

- 新增、改名、删除、上移 / 下移调顺序
- 每项一个开关，控制「是否出现在首页筛选条」；关掉后录入时仍然可选
- 改名会把库里已有菜谱的 `category` 与搜索语料一起改掉；删除只从清单里去掉，老菜谱的分类字符串保留，编辑页用「清单 ∪ 当前值」兜底显示
- 首次打开默认「早餐 / 午餐 / 晚餐」置顶且只在首页显示这三类，荤菜 / 素菜 / 汤羹 / 主食 / 凉菜 / 烘焙 / 其他排在后面、默认不上首页

### 备份

- 导出 `.bestobak`：一个 zip，内含 `manifest.json`（版本、时间、计数、分类清单与首页显示设置、排序方式）、`data.json`（五张表全量数据）、`photos/`（成品照与步骤图原图），落点由系统文件选择器选
- 从备份文件导入：覆盖式，菜谱、图片、分类清单、显示设置一起换成本份备份里的，导入前二次确认
- 老版本导出的备份没有 `config` 字段，导入后保持当前设置，不会把分类清空

### 权限

App 不申请网络权限，也不读通讯录、定位之类的无关权限。

- 选图走系统 Photo Picker，不需要相册权限
- 保存分享图到相册：Android 10 及以上走 MediaStore，不需要权限；只有 Android 8/9 需要 `WRITE_EXTERNAL_STORAGE`（manifest 内用 `maxSdkVersion=28` 限定）
- 分享图片通过 FileProvider 临时授权，只对这一次分享生效

## 技术栈

| 层 | 选型 |
| --- | --- |
| 构建 | AGP 8.5.2、Gradle 9.6.0（wrapper）、Kotlin 2.0.20、KSP 2.0.20-1.0.25、JDK 21 构建 |
| UI | Jetpack Compose、Material 3（BOM 2024.10.00）、navigation-compose 2.8.3 |
| 数据 | Room 2.6.1（KSP）+ StateFlow + 单事务保存 |
| 图片 | Coil 2.6.0；选图 `PickMultipleVisualMedia` |
| 架构 | 单 Activity + 手写 `AppContainer`，没有 DI 框架 |

`compileSdk 35 / targetSdk 35 / minSdk 26`，源码与字节码目标 Java 17。

没有引入 Hilt / Dagger：整个 App 只有五张表、一个仓库、一个 ViewModel，构造函数注入写在 `BestoApp.kt` 的 `AppContainer` 里，三十行就够，省掉注解处理器和构建时间。

## 数据模型

```
dish ──┬── ingredient        食材：分组 + 名称 + 用量 + 处理备注
       ├── cook_step         步骤：序号 + 说明 + 预计耗时 + 小贴士 + 示意图
       ├── step_ingredient   步骤↔食材：这一步放了什么 + 这一步的用量
       └── dish_photo        成品照：路径 + 是否封面 + 排序
```

几个刻意的取舍：

- **`dish.searchText` 是冗余列**：保存时由仓库把菜名、分类、简介、备注、食材、步骤拼成一段归一化文本写进去，搜索时一条 `LIKE` 扫完，不用 join 五张表。几百道菜的量级下，这是最省事也最快的做法。
- **图片存文件不存 BLOB**：照片压缩后（长边 1280、JPEG 85）落在私有目录 `files/dish_photos/`，库里只存相对路径，数据库体积可控，备份直接打包目录。
- **步骤图用一列而不是新表**：每步最多一张，`cook_step.stepPhotoPath` 一个可空 `TEXT` 足够，查询也不需要额外 join。
- **不做 `cook_log`**：既然不记录「做过几次、上次什么时候做」，也就没有回填实际耗时的入口，`durationSec` 语义唯一，就是预计值。

数据库版本 2。`MIGRATION_1_2` 只做一件事：`ALTER TABLE cook_step ADD COLUMN stepPhotoPath TEXT`，老库带数据升级不丢东西（已在带数据的 v1 库上实测）。

## 工程结构

```
besto/
├── app/src/main/java/com/chenyachao/besto/
│   ├── BestoApp.kt              AppContainer：database / dao / repository
│   ├── MainActivity.kt          单 Activity，装载主题与根路由
│   ├── data/                    Room 实体、DAO、数据库与迁移、草稿模型、分类清单、仓库
│   ├── ui/                      AppRoot（NavHost）与列表 / 详情 / 编辑 / 设置 / 分享弹窗
│   │   └── theme/               Material 3 配色与排版
│   ├── util/                    图片存储、备份打包、分享长图绘制、文本归一化、耗时格式化
│   └── viewmodel/               DishViewModel：筛选、草稿编辑、保存事务
├── app/src/test/java/.../DishFilterTest.kt    搜索与筛选的 8 个单元测试
├── docs/screenshots/            真机 / 模拟器截图
├── gradle/wrapper/              Gradle Wrapper（含 jar，克隆即可构建）
├── 小趴菜-开发规划.md            需求、数据模型、里程碑与逐轮迭代记录
└── README.md
```

## 快速开始

需要 JDK 17 及以上（本项目用 21 构建）、Android SDK Platform 35。

```bash
git clone git@github.com:chenyachao/besto.git
cd besto

# 用 Android Studio 直接打开也行，或走命令行：
./gradlew assembleDebug        # Windows: .\gradlew.bat assembleDebug

# 单元测试（搜索与筛选，8 个用例）
./gradlew testDebugUnitTest

# 装到设备
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

产物在 `app/build/outputs/apk/debug/app-debug.apk`，约 18 MB。

`local.properties`（SDK 路径）和 `build/` 之类的产物都在 `.gitignore` 里，前者由 Android Studio 打开项目时自动生成。

> 依赖仓库配了阿里云镜像并保留 `google()` / `mavenCentral()` 兜底。海外网络下如果镜像反而拖慢，可以删掉 `settings.gradle.kts` 里那几行 `maven.aliyun.com`。

## 已知问题

- 装新包后**第一次**冷启动，偶尔会短暂显示「还没记录过菜」，再启动一次数据就回来（WAL 尚未落盘时的读取时序），不影响数据本身
- 深色模式外观、Android 8/9 的存储权限分支还没实测
- 分享长图只取一张封面，多张成品照不会拼进去

## 后面想做的

- 跟做模式：全屏一步一步走，带倒计时，屏幕常亮
- 步骤图支持直接拍照，不只从相册选
- 分享长图支持多张成品照
- 深色模式配色打磨

## 反馈

用着有问题或者想要什么功能，欢迎开 Issue。仓库里的 `小趴菜-开发规划.md` 记着每一轮需求、设计取舍和实测结论，想看某个决定为什么这么做，那里有答案。

## 许可

本项目暂未附带开源许可证，默认保留所有权利。如果你想复用其中某段代码，开个 Issue 说明用途即可。

---

<sub>个人项目，一边用一边改。作者 <a href="https://github.com/chenyachao">chenyachao</a>。</sub>