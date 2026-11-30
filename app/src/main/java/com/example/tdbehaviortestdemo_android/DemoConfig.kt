package com.TrustDecision.TDBehaviorTestDemo

/**
 * Demo 可配置参数统一入口。
 *
 * 对外演示或切换环境时只修改本文件，避免 SDK 初始化、风险查询和页面代码
 * 分别维护同一参数而产生不一致。
 */
internal object DemoConfig {
    const val PARTNER = ""
    const val PARTNER_KEY = ""
    const val APP_KEY = ""
    const val COUNTRY = ""

    const val BEHAVIOR_HOST = ""
    const val BEHAVIOR_CONFIG_URL = ""
    const val BEHAVIOR_UPLOAD_URL = ""
    const val BEHAVIOR_HTTP_TIMEOUT_SECONDS = 15.0f
    const val BEHAVIOR_COLLECT_TIMEOUT_SECONDS = 0.5f
    const val BEHAVIOR_KEEP_NAVI_INFO = false

    const val PRIVACY_POLICY_URL = "https://trustdecision.com/privacy-policy"
    const val HTTP_TIMEOUT_MS = 15_000

    val RISK_URL = "https://${COUNTRY}.apitd.net/device/v3"
    private val LIVENESS_DATA_CENTER = when (COUNTRY.lowercase()) {
        "idna" -> "id"
        "sg", "id" -> COUNTRY.lowercase()
        else -> "sg"
    }
    val LIVENESS_LICENSE_URL =
        "https://${LIVENESS_DATA_CENTER}-credit.apitd.net/verification/kyc/sdk/liveness/license/v1"
}
