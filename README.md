# taixu

面向 Android 12+ Root 设备的轻量显示层框架。内容直接绘制在 SurfaceFlinger 合成层，不注入目标应用；截图与录屏自动跳过，触摸事件完全穿透，音量键即可唤起。

## 特性

- **零应用注入**：独立 root daemon 运行，不修改目标应用进程内存、不加载 so、不申请无障碍或系统悬浮窗权限。
- **SurfaceFlinger 寄生层**：以系统合成层方式创建独立 Surface，不占用 WindowManager 窗口。
- **截图与录屏跳过**：`setSkipScreenshot(true)`，常规截屏与录屏不包含该层。
- **触摸穿透**：`setTrustedOverlay(true)`，显示时滑动、点击、打字全部直达下层应用。
- **音量键独占**：原生 `evdev` + `EVIOCGRAB` 抓取按键，触发时不弹出系统音量界面。
- **悬浮 AI 面板**：独立面板支持手动提问，请求在独立进程执行，兼容 OpenAI 格式接口。
- **全参数热配置**：透明度、字号、位置、目标包名、层名、模型与接口地址均可在应用内调整。
- **内置小白教程**：应用内「使用教程 ›」提供从授权到排错的完整图文步骤与常见问题。

## 运行要求

| 项目 | 要求 |
| --- | --- |
| Android 版本 | 12 及以上（依赖 `setSkipScreenshot` / `setTrustedOverlay`，API 31+） |
| Root | KernelSU / Magisk 等，需向 taixu 授予 root 权限 |
| 网络 | 仅在触发解答或手动提问时需要；API Key 由使用者自备 |

## 安装与上手

1. 从 [Releases](https://github.com/huizihang/taixu/releases) 下载 `taixu.apk` 并安装。
2. 在 Root 管理器中授予 taixu root 权限（首次打开时弹窗点允许）。
3. 打开 taixu → 点「一键拉起」，顶部状态点变绿、出现 `VolumeDialog#` 层信息即成功。
4. 在「接口与目标」填入自备 API Base / Model / API Key，确认目标应用包名，调好显示参数，点「保存并应用」。
5. 打开目标应用，按 **音量 +** 触发显示或收起，按 **音量 −** 立即隐藏；也可点「显示悬浮面板」手动提问。
6. 点「停止服务」可随时退出；设备重启后服务不自启，重新打开应用点一次「一键拉起」即可。

完整步骤与常见问题的解决办法见应用内「使用教程 ›」。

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

## 许可

MIT，见 [LICENSE](LICENSE)。
