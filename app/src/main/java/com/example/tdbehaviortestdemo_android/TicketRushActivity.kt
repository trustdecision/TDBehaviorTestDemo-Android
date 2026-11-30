package com.TrustDecision.TDBehaviorTestDemo

import android.app.AlertDialog
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.Button
import android.widget.RadioGroup
import android.widget.TextView

class TicketRushActivity : BaseAuthActivity() {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var processingDialog: AlertDialog? = null
    private var paymentDialog: AlertDialog? = null
    private var selectedAmount = "¥102.00"
    private lateinit var submitOrderButton: Button
    private var releaseSecondsRemaining = TICKET_RELEASE_COUNTDOWN_SECONDS
    // Dialog.isShowing 只是窗口状态，不能作为防重复提交锁。自动化连续点击产生的
    // 事件可能已在主线程队列中等待；支付弹窗关闭后，后续事件会再次命中底层按钮。
    // 使用独立业务状态后，触摸仍会被 SDK 采集，但只允许第一次点击创建订单。
    private var orderSubmissionInProgress = false

    private val updateTicketReleaseCountdown = object : Runnable {
        override fun run() {
            if (isFinishing || isDestroyed) return
            if (releaseSecondsRemaining > 0) {
                submitOrderButton.isEnabled = false
                submitOrderButton.text = getString(
                    R.string.ticket_release_countdown,
                    releaseSecondsRemaining
                )
                releaseSecondsRemaining--
                mainHandler.postDelayed(this, COUNTDOWN_TICK_MS)
            } else {
                submitOrderButton.text = getString(R.string.submit_order)
                submitOrderButton.isEnabled = true
            }
        }
    }

    private val finishOrderProcessing = Runnable {
        if (!orderSubmissionInProgress) return@Runnable
        processingDialog?.dismiss()
        processingDialog = null
        if (!isFinishing && !isDestroyed) showPaymentDialog()
    }

    @Suppress("DEPRECATION")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = getColor(R.color.ticket_blue)
        window.decorView.systemUiVisibility = 0
        setContentView(R.layout.activity_ticket_rush)
        preventInitialInputFocus()

        findViewById<Button>(R.id.ticket_back_button).setOnClickListener { finish() }

        val seatGroup = findViewById<RadioGroup>(R.id.seat_group)
        seatGroup.setOnCheckedChangeListener { _, checkedId ->
            selectedAmount = when (checkedId) {
                R.id.first_class_option -> "¥178.00"
                else -> "¥102.00"
            }
        }

        submitOrderButton = findViewById(R.id.submit_order_button)
        submitOrderButton.setOnClickListener {
            showOrderProcessing()
        }
        mainHandler.removeCallbacks(updateTicketReleaseCountdown)
        releaseSecondsRemaining = TICKET_RELEASE_COUNTDOWN_SECONDS
        updateTicketReleaseCountdown.run()
    }

    private fun showOrderProcessing() {
        // OnClick 都在主线程串行执行。第一次点击先同步修改状态，已经排队的连续
        // 点击即使随后执行，也只能走到这里返回，不会再次创建处理/支付弹窗。
        if (orderSubmissionInProgress) return
        orderSubmissionInProgress = true

        val content = layoutInflater.inflate(R.layout.dialog_order_processing, null)
        processingDialog = AlertDialog.Builder(this)
            .setView(content)
            .setCancelable(false)
            .create()
            .also { it.show() }

        mainHandler.removeCallbacks(finishOrderProcessing)
        mainHandler.postDelayed(finishOrderProcessing, ORDER_PROCESSING_DELAY_MS)
    }

    private fun showPaymentDialog() {
        val content = layoutInflater.inflate(R.layout.dialog_payment, null)
        content.findViewById<TextView>(R.id.payment_amount).text = selectedAmount
        val payButton = content.findViewById<Button>(R.id.pay_button)

        val dialog = AlertDialog.Builder(this)
            .setView(content)
            // 支付弹窗只能由明确的按钮操作关闭。点击 Cancel 后释放提交锁，
            // 用户可以再次点击抢票按钮，重新进入订单处理和支付流程。
            .setNegativeButton(R.string.cancel) { _, _ ->
                orderSubmissionInProgress = false
            }
            .setCancelable(false)
            .create()
        dialog.setCanceledOnTouchOutside(false)
        paymentDialog = dialog
        dialog.setOnDismissListener {
            if (paymentDialog === dialog) paymentDialog = null
        }
        payButton.setOnClickListener {
            // Pay Now 是明确的流程结束操作。先释放锁，再关闭弹窗；之后用户
            // 仍可通过抢票按钮发起下一次订单，但弹窗外点击不会进入这里。
            orderSubmissionInProgress = false
            dialog.dismiss()
            submitRiskCheck(payButton, getString(R.string.payment_risk_result_title))
        }
        dialog.show()
    }

    override fun onDestroy() {
        mainHandler.removeCallbacks(updateTicketReleaseCountdown)
        mainHandler.removeCallbacks(finishOrderProcessing)
        processingDialog?.dismiss()
        processingDialog = null
        paymentDialog?.dismiss()
        paymentDialog = null
        orderSubmissionInProgress = false
        super.onDestroy()
    }

    private companion object {
        const val TICKET_RELEASE_COUNTDOWN_SECONDS = 10
        const val COUNTDOWN_TICK_MS = 1_000L
        const val ORDER_PROCESSING_DELAY_MS = 1_500L
    }
}
