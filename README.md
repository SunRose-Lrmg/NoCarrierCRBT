# NoCarrierCRBT

LSPosed 模块：作用于 `com.android.phone`、`com.android.server.telecom`、`com.google.android.dialer`、`com.android.incallui`，在运营商配置层关闭 `carrier_vt_available_bool`、所有 `*crbt*`/`*video_ring*` 布尔项及 `ImsManager` VT 状态，彻底屏蔽 5G 视频彩铃广告；不影响 VoLTE/5G VoNR 语音通话。内置本地 `:xposed-stub`，无外部仓库依赖。
