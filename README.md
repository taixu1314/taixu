<div align="center">

# taixu

### 把信息叠在光里 —— 零注入的 Android 合成层显示框架

[![Android](https://img.shields.io/badge/Android-12%2B-8CC9B0?style=flat-square)](https://developer.android.com)
[![Root](https://img.shields.io/badge/Root-KernelSU%20%2F%20Magisk-8FB6D9?style=flat-square)](https://kernel.org/)
[![Release](https://img.shields.io/badge/Release-v1.1-B4D2EC?style=flat-square)](https://github.com/taixu1314/taixu/releases/tag/v1.1)
[![License](https://img.shields.io/badge/License-MIT-8392A8?style=flat-square)](LICENSE)

**不注入目标应用，不占窗口，不挡触摸，不进截屏。一行淡灰小字，安静地浮在系统画面之上。**

[下载 APK（Releases）](https://github.com/taixu1314/taixu/releases/tag/v1.1) · [在线介绍页](https://taixu-sf-layer.app.workbuddy.host/?sharecode=FS2PGPTGAS) · [应用内小白教程](#内置教程) · [支持开发](#支持开发)

</div>

---

## 为什么是 taixu

传统做法要么往目标 App 里注入代码，要么申请无障碍权限或系统悬浮窗，副作用大、痕迹明显。taixu 换了一条路径：**直接在 SurfaceFlinger 合成阶段插入一层极轻的 Surface**。目标应用进程完全不被触碰。

| 方案 | 注入目标 App | 无障碍权限 | 悬浮窗权限 | 截屏可见 | 触摸穿透 |
| --- | :---: | :---: | :---: | :---: | :---: |
| Xposed / LSPosed Hook | 是 | 否 | 否 | 视实现 | 视实现 |
| 无障碍悬浮文字 | 否 | 是 | 否 | 通常可见 | 需额外处理 |
| 系统悬浮窗 | 否 | 否 | 是 | 通常可见 | 需额外处理 |
| **taixu（SF 寄生层）** | **否** | **否** | **否** | **跳过** | **原生穿透** |

## 核心能力

- **零应用注入** — 独立 root daemon 运行，不修改目标应用进程内存、不加载 so、不改布局树与焦点链。
- **淡灰小字，克制呈现** — 透明度、字号、纵向位置实时可调；默认 20% 透明度、46px、屏幕 31% 位置。
- **截图与录屏跳过** — `setSkipScreenshot(true)`，常规截屏与录屏不包含该层。
- **触摸完全穿透** — `setTrustedOverlay(true)`，显示时滑动、点击、打字全部直达下层应用。
- **音量键独占触发** — 原生 `evdev` + `EVIOCGRAB` 抓取按键：按 **音量 +** 出题或收起，按 **音量 −** 立即隐藏，不弹系统音量条。
- **悬浮 AI 面板** — 独立可拖动面板支持手动提问，兼容任意 OpenAI 格式接口，并带网页搜索回退。
- **一键启停，重启不自启** — 需要时才拉起，不用时彻底退出；不常驻系统服务。
- **应用内完整教程** — 从 Root 授权到常见问题，7 个分节 + 快跳目录 + 折叠 FAQ，小白照着做即可。

## 运行要求

| 项目 | 要求 |
| --- | --- |
| Android 版本 | 12 及以上（依赖 `setSkipScreenshot` / `setTrustedOverlay`，API 31+） |
| Root | KernelSU / Magisk 等，需向 taixu 授予 root 权限 |
| 网络 | 仅在触发解答或手动提问时需要；API Key 由使用者自备 |

## 30 秒上手

1. 下载并安装 [taixu.apk](https://github.com/taixu1314/taixu/releases/tag/v1.1)，在 Root 管理器里授予权限。
2. 打开 taixu → 点「一键拉起」，状态点变绿、出现 `VolumeDialog#` 层信息即成功。
3. 填入自备 API Base / Model / API Key，确认目标应用包名，调好显示效果，点「保存并应用」。
4. 切到目标应用，按 **音量 +** 触发，按 **音量 −** 隐藏；也可点「显示悬浮面板」手动提问。

> 设备重启后服务不自启，重新打开应用点一次「一键拉起」即可；本机配置不会丢失。

## 内置教程

应用标题栏右侧「**使用教程 ›**」是一页完整的中文上手指南：

- 00 先看懂它 · 01 开始前的准备 · 02 第一次设置（6 步）· 03 日常怎么用
- 04 停止与重启 · 05 常见问题（9 条可展开问答）· 06 隐私与须知

## 配置项

| 键 | 默认值 | 说明 |
| --- | --- | --- |
| `target` | `com.chaoxing.mobile` | 目标应用包名，可改为任意应用 |
| `alpha` | `0.2` | 文字透明度 |
| `size` | `46` | 字号（px） |
| `pos` | `0.31` | 纵向位置比例（0–1） |
| `layer` | `VolumeDialog` | SurfaceFlinger 寄生层名称 |
| `z` | `2147000000` | 合成层级 |
| `search` | `true` | 模型不可用时启用网页搜索回退 |
| `grab` | `true` | 独占音量键输入 |
| `api_base` | `https://api.deepseek.com` | OpenAI 兼容接口地址 |
| `model` | `deepseek-flash` | 模型名称 |
| `api_key` | *空* | 使用者自备密钥，安装包不内置 |

## 从源码构建

```bash
export JAVA_HOME=/path/to/jdk-17
export ANDROID_HOME=/path/to/android-sdk
# 需要 platform 34 与 build-tools 34.0.0
bash build.sh
```

产物为 `taixu.apk`。本地构建会生成独立签名（见 `.gitignore` 中的 `taixu.keystore`），与 Releases 中的预编译包签名不同，两者不能互相覆盖升级。

## 隐私与边界

- 仓库与发布包不含任何 API Key、账号、手机号、设备标识或本机配置。
- daemon 日志仅记录文本长度与状态位，不写入题目、答案或密钥正文；读屏临时文件读取后立即删除。
- 所有配置仅保存在设备本地，不提供云同步，不上传使用记录。
- 仅作用于本机显示合成层；不改变服务端校验、摄像头或外部监考环境。请仅在本人拥有完全控制权的设备上使用，并遵守所在场景的规则。

## 支持开发

如果 taixu 帮你省了时间，可以通过以下方式支持后续维护（完全自愿，功能不依赖赞助）：

- **爱发电**：[afdian.com](https://afdian.com/)（主页链接待补充）
- **微信 / 支付宝**：见下方收款码，或访问[在线介绍页](https://taixu-sf-layer.app.workbuddy.host/?sharecode=FS2PGPTGAS#support)切换查看

| 微信 | 支付宝 |
| :---: | :---: |
| <img src="donate/wechat.svg" width="180" alt="微信收款码"> | <img src="donate/alipay.svg" width="180" alt="支付宝收款码"> |

> 维护者替换 `donate/wechat.png` 与 `donate/alipay.png` 即可上线真实收款码；当前显示的是无个人信息的占位图。

## 许可

MIT，见 [LICENSE](LICENSE)。
