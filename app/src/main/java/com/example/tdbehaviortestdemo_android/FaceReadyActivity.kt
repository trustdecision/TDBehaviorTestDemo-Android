package com.TrustDecision.TDBehaviorTestDemo

import android.app.AlertDialog
import android.os.Bundle
import android.util.Log
import android.widget.Button
import android.widget.ImageButton
import com.trustdecision.mobrisk.TDRisk
import com.trustdecision.mobrisk.TDRiskLivenessCallback
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener

class FaceReadyActivity : BaseAuthActivity() {
    private lateinit var startButton: Button
    private lateinit var replayAttackButton: Button
    private var livenessLicense: String? = null
    private var loading = false
    private var pendingLivenessTitle: String? = null
    private var pendingLivenessContent: String? = null
    private var pendingRiskTitle: String? = null
    private var resultPresentationScheduled = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_face_ready)

        findViewById<ImageButton>(R.id.face_close_button).setOnClickListener { finish() }
        startButton = findViewById(R.id.face_start_button)
        replayAttackButton = findViewById(R.id.face_replay_attack_button)
        startButton.setOnClickListener {
            VideoOutputHook.stopHook()
            startLiveness()
        }
        replayAttackButton.setOnClickListener {
            VideoOutputHook.startHook(this)
            startLiveness()
        }
    }

    private fun startLiveness() {
        if (loading) return
        loading = true
        startButton.isEnabled = false
        replayAttackButton.isEnabled = false
        startButton.text = getString(R.string.face_ready_preparing)

        livenessLicense?.let {
            showLiveness(it)
            return
        }
        SdkClient.requestLivenessLicense { result ->
            if (isFinishing || isDestroyed) return@requestLivenessLicense
            result.fold(
                onSuccess = {
                    livenessLicense = it
                    showLiveness(it)
                },
                onFailure = {
                    VideoOutputHook.stopHook()
                    restoreStartButton()
                    AlertDialog.Builder(this)
                        .setTitle(R.string.face_license_error_title)
                        .setMessage(it.message ?: it.javaClass.simpleName)
                        .setPositiveButton(android.R.string.ok, null)
                        .show()
                }
            )
        }
    }

    private fun showLiveness(license: String) {
        TDRisk.showLiveness(this, license, object : TDRiskLivenessCallback {
            override fun onSuccess(result: String?) {
                Log.d(TAG, "Liveness success: $result")
                finishLivenessAndShowResult(
                    getString(R.string.face_success_title),
                    formatLivenessResult(result),
                    getString(R.string.face_success_risk_title)
                )
            }

            override fun onError(errorCode: String?, errorMessage: String?, sequenceId: String?) {
                Log.d(
                    TAG,
                    "Liveness failed: code=$errorCode, message=$errorMessage, sequenceId=$sequenceId"
                )
                val result = JSONObject()
                    .put("error_code", errorCode.orEmpty())
                    .put("error_message", errorMessage.orEmpty())
                    .put("sequence_id", sequenceId.orEmpty())
                    .toString(2)
                finishLivenessAndShowResult(
                    getString(R.string.face_failed_title),
                    result,
                    getString(R.string.face_failed_risk_title)
                )
            }
        })
    }

    private fun finishLivenessAndShowResult(title: String, content: String, riskTitle: String) {
        runOnUiThread {
            VideoOutputHook.stopHook()
            if (isFinishing || isDestroyed) return@runOnUiThread
            restoreStartButton()
            pendingLivenessTitle = title
            pendingLivenessContent = content
            pendingRiskTitle = riskTitle
            presentPendingLivenessResult()
        }
    }

    private fun formatLivenessResult(result: String?): String {
        val raw = result.orEmpty().ifBlank { return "{}" }
        return runCatching {
            when (val value = JSONTokener(raw).nextValue()) {
                is JSONObject -> value.toString(2)
                is JSONArray -> value.toString(2)
                else -> raw
            }
        }.getOrDefault(raw)
    }

    private fun presentPendingLivenessResult() {
        if (resultPresentationScheduled || pendingLivenessTitle == null) return
        resultPresentationScheduled = true
        startButton.postDelayed({
            resultPresentationScheduled = false
            if (isFinishing || isDestroyed || !hasWindowFocus()) return@postDelayed

            val title = pendingLivenessTitle ?: return@postDelayed
            val content = pendingLivenessContent ?: "{}"
            val riskTitle = pendingRiskTitle ?: return@postDelayed
            pendingLivenessTitle = null
            pendingLivenessContent = null
            pendingRiskTitle = null

            showScrollableResult(
                title,
                content,
                getString(R.string.confirm),
                cancelable = false
            ) {
                submitRiskCheck(startButton, riskTitle)
            }
        }, RESULT_PRESENTATION_DELAY_MS)
    }

    override fun onResume() {
        super.onResume()
        presentPendingLivenessResult()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) presentPendingLivenessResult()
    }

    private fun restoreStartButton() {
        loading = false
        startButton.isEnabled = true
        replayAttackButton.isEnabled = true
        startButton.text = getString(R.string.face_ready_start)
    }

    override fun onDestroy() {
        VideoOutputHook.stopHook()
        super.onDestroy()
    }

    private companion object {
        const val TAG = "TDBehaviorFaceScene"
        const val RESULT_PRESENTATION_DELAY_MS = 300L
    }
}
