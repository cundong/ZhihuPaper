<a id="中文"></a>
<h1 align="center">
  <img src="ic_launcher-web.png" width="88" height="88" alt="新奇日报的红山玉龙图标"><br>
  新奇日报
</h1>

<p align="center"><strong>轻量、无账号、无广告的知乎日报 Android 阅读器</strong></p>

<p align="center">
  <strong>中文版</strong> · <a href="README.en.md">英文版</a>
</p>

<p align="center">
  <a href="#界面预览">界面预览</a> · <a href="#快速开始">快速开始</a> · <a href="#测试与贡献">测试与贡献</a> · <a href="PRIVACY.md">隐私说明</a>
</p>

## 界面预览

| 首页 | 文章详情 |
| :---: | :---: |
| <img src="screenshot/home.webp" width="220" alt="首页头图与日报列表"> | <img src="screenshot/article.webp" width="220" alt="文章正文与底部阅读工具栏"> |
| **我的收藏** | **设置** |
| <img src="screenshot/favorites.webp" width="220" alt="我的收藏列表及筛选标签"> | <img src="screenshot/settings.webp" width="220" alt="大字号、夜间模式和图片加载选项"> |

## 功能

| 场景 | 当前支持 |
| --- | --- |
| 日报阅读 | 浏览最新一期，按日期加载往期内容。正文支持目录、阅读位置恢复和上一篇／下一篇切换。 |
| 我的收藏 | 在文章页点星标添加或取消收藏；在收藏页搜索本地记录，或按「收藏」「稍后读」「全部」筛选。 |
| 离线阅读 | 通过 WorkManager 调度离线同步，网络不可用时回退到已有缓存。 |
| 阅读设置 | 正文大字号、夜间模式、仅在 Wi-Fi 下加载图片。支持预览、缩放和保存文章图片。 |
| 分享与链接 | 通过 Android 分享文章标题和链接；已安装印象笔记时可向它发送内容。支持日报文章深链。 |

收藏和阅读状态保存在本机，Android 自动备份已关闭。旧版的稍后读、标签、短评和摘录仍由本地数据库保存；当前界面没有新增稍后读或编辑标签、短评、摘录的入口，也不支持导入、导出或云同步。卸载会删除本地记录。

## 快速开始

需要 **JDK 21**、**Android SDK Platform 36**、**Build-Tools 35.0.0** 和 **Platform-Tools**。设置 `ANDROID_HOME`，或在仓库根目录的 `local.properties` 里设置 `sdk.dir`。仓库自带 Gradle Wrapper，无需另装 Gradle；Windows 使用 `gradlew.bat`。

在仓库根目录构建调试包，再安装到已连接的设备或模拟器：

```bash
./gradlew --no-daemon :app:assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

如果同时连接多个设备，用 `adb devices` 查找序列号，并在 `install` 前加 `-s` 和对应序列号。调试构建不需要正式签名密钥。

## 测试与贡献

| 目标 | 入口 |
| --- | --- |
| 验证调试构建、JVM 单测和 Lint | `./scripts/verify-ci.sh` |
| 在 Android 14 实际执行设备测试 | [GitHub Actions 模拟器检查](https://github.com/cundong/ZhihuPaper/actions/workflows/android-emulator.yml)，手动选择 `feed`（首页专项）或 `all`（全量） |
| 验证正式发布包 | 配置签名后运行 `./scripts/verify-release.sh`，检查 APK 内容、大小和签名 |

常规 CI 会编译设备测试 APK，不会启动模拟器。贡献者和编码助手可先看[贡献指南](CONTRIBUTING.md)和[项目约定](AGENTS.md)，选择与改动匹配的验证项。

<details>
<summary><strong>配置正式签名</strong></summary>

在仓库外创建 Java 属性文件，填写 `storeFile`、`storePassword`、`keyAlias` 和 `keyPassword`，将环境变量 `ZHIHUPAPER_KEYSTORE_PROPERTIES` 指向该文件。未设置环境变量时，构建先查找根目录下被 Git 忽略的 `keystore.properties`，再查找用户目录下的 `.config/zhihupaper/signing/keystore.properties`。相对的 `storeFile` 路径以属性文件所在目录为准。不要提交密钥、口令或配置文件。

```bash
./gradlew --no-daemon clean :app:assembleRelease
```

产物位于 `app/build/outputs/apk/release/app-release.apk`。发布检查还会验证它不超过 2.75 MiB。

</details>

## 工程概览

| 领域 | 当前配置 |
| --- | --- |
| 构建 | JDK 21，Java 8 源码与字节码，Gradle 8.11.1，Android Gradle Plugin 8.10.1 |
| Android | 最低 API 21，编译与目标 API 36 |
| 界面 | AndroidX、Material Components；`:photoview` 为内置的图片缩放模块 |
| 网络与解析 | OkHttp 4.12.0、Gson 2.13.2、Jsoup 1.21.2 |
| 图片、后台与数据 | Glide 4.16.0、WorkManager 2.10.0、SQLite（架构版本 9） |

`:app` 包含应用与测试。正文使用本地 HTML 模板和受限 WebView 渲染；应用禁止明文网络流量。正式构建开启 R8 和资源裁剪。

## 项目边界与许可

- **界面语言**：应用界面目前仅提供中文；这个切换入口只切换项目文档。
- **内容来源**：应用从知乎日报接口获取列表和正文。接口及内容不由本项目控制，服务不可用时只能读取已有缓存。
- **项目关系**：这是独立开源项目，不是知乎官方客户端，也不代表知乎。

支持 `http(s)://daily.zhihu.com/story/…` 和 `zhihudaily://story/…`。这些是普通深链，不是 Android 已验证的应用链接。

源代码采用 [Apache 2.0 许可证](LICENSE)。上游接口、文章、图片及相关商标不在该许可范围内。详见[隐私说明](PRIVACY.md)和[第三方声明](THIRD_PARTY_NOTICES.md)。
