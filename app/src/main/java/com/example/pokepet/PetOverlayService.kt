package com.example.pokepet

import android.animation.ObjectAnimator
import android.animation.PropertyValuesHolder
import android.app.*
import android.content.Intent
import android.graphics.PixelFormat
import android.os.*
import android.view.*
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import coil.ImageLoader
import coil.decode.GifDecoder
import coil.decode.ImageDecoderDecoder
import coil.load
import java.io.File
import kotlin.math.abs
import kotlin.random.Random

class PetOverlayService : Service() {

    companion object {
        const val ACTION_UPDATE_CONFIG = "UPDATE_CONFIG"
        const val ACTION_RESET_POSITION = "RESET_POSITION"
        const val ACTION_PLAY_ANIM = "PLAY_ANIM"
        const val EXTRA_ANIM_TYPE = "ANIM_TYPE"
        var isRunning = false
    }

    private lateinit var windowManager: WindowManager
    private lateinit var prefs: PetPrefs
    private lateinit var rootContainer: FrameLayout
    private lateinit var petImage: ImageView
    private lateinit var bubbleText: TextView
    private lateinit var params: WindowManager.LayoutParams

    private val handler = Handler(Looper.getMainLooper())
    private var lastInteractTime = System.currentTimeMillis()
    private var isSleeping = false
    private var screenWidth = 1080
    private var screenHeight = 2200

    private val aiLoop = object : Runnable {
        override fun run() {
            val idleMs = System.currentTimeMillis() - lastInteractTime
            val sleepLimitMs = prefs.idleSleepMinutes * 60_000L
            if (!isSleeping && idleMs > sleepLimitMs) {
                enterSleep()
            } else if (!isSleeping && prefs.freeRoamEnabled) {
                performRandomWalk()
            }
            handler.postDelayed(this, 3200L)
        }
    }

    override fun onCreate() {
        super.onCreate()
        isRunning = true
        prefs = PetPrefs(this)
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager

        val metrics = resources.displayMetrics
        screenWidth = metrics.widthPixels
        screenHeight = metrics.heightPixels

        startForegroundNotification()
        setupOverlayView()
        refreshPetAppearance()
        handler.postDelayed(aiLoop, 2500L)
    }

    private fun startForegroundNotification() {
        val channelId = "poke_pet_v2_channel"
        val channel = NotificationChannel(channelId, "寶可夢桌寵陪伴中", NotificationManager.IMPORTANCE_LOW)
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)

        val notification = Notification.Builder(this, channelId)
            .setContentTitle("寶可夢正在螢幕上陪妳")
            .setContentText("打開 App 可切換夥伴與設定")
            .setSmallIcon(android.R.drawable.star_on)
            .build()
        startForeground(202, notification)
    }

    private fun setupOverlayView() {
        rootContainer = FrameLayout(this)
        petImage = ImageView(this).apply { scaleType = ImageView.ScaleType.FIT_CENTER }
        bubbleText = TextView(this).apply {
            textSize = 12f
            setTextColor(0xFFFFF8E1.toInt())
            setPadding(16, 6, 16, 6)
            setBackgroundColor(0xBB211A30.toInt())
            visibility = View.GONE
        }

        val sizePx = dpToPx(prefs.petSizeDp)
        rootContainer.addView(petImage, FrameLayout.LayoutParams(sizePx, sizePx).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
        })
        rootContainer.addView(bubbleText, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
        })

        params = WindowManager.LayoutParams(
            sizePx + dpToPx(24),
            sizePx + dpToPx(36),
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = screenWidth - sizePx - dpToPx(30)
            y = screenHeight - sizePx - dpToPx(180)
        }

        setupTouchInteractions()
        windowManager.addView(rootContainer, params)
    }

    private fun setupTouchInteractions() {
        var initialX = 0
        var initialY = 0
        var initialTouchX = 0f
        var initialTouchY = 0f
        var isDragging = false

        val longPressRunnable = Runnable {
            if (!isDragging) triggerAnimation("cuddle")
        }

        rootContainer.setOnTouchListener { _, event ->
            lastInteractTime = System.currentTimeMillis()
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    initialTouchX = event.rawX
                    initialTouchY = event.rawY
                    isDragging = false
                    handler.postDelayed(longPressRunnable, 450L)
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - initialTouchX).toInt()
                    val dy = (event.rawY - initialTouchY).toInt()
                    if (abs(dx) > 12 || abs(dy) > 12) {
                        isDragging = true
                        handler.removeCallbacks(longPressRunnable)
                        params.x = initialX + dx
                        params.y = initialY + dy
                        windowManager.updateViewLayout(rootContainer, params)
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    handler.removeCallbacks(longPressRunnable)
                    if (!isDragging) {
                        if (isSleeping) triggerAnimation("stretch")
                        else if (event.y < rootContainer.height * 0.48f) triggerAnimation("skill")
                        else triggerAnimation("tilt")
                    }
                    true
                }
                else -> false
            }
        }
    }

    private fun refreshPetAppearance() {
        val line = PokemonRepository.allLines.find { it.id == prefs.selectedPokemonId }
            ?: PokemonRepository.allLines.first()
        val stageIdx = prefs.getCurrentStageIndex(line)
        val stage = line.stages[stageIdx]

        val sizePx = dpToPx(prefs.petSizeDp)
        petImage.layoutParams = FrameLayout.LayoutParams(sizePx, sizePx).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
        }
        params.width = sizePx + dpToPx(24)
        params.height = sizePx + dpToPx(36)
        windowManager.updateViewLayout(rootContainer, params)

        val loader = ImageLoader.Builder(this)
            .components {
                if (Build.VERSION.SDK_INT >= 28) add(ImageDecoderDecoder.Factory())
                else add(GifDecoder.Factory())
            }.build()

        val customPath = prefs.getCustomImagePath(line.id, stageIdx)
        if (customPath != null && File(customPath).exists()) {
            petImage.load(File(customPath), loader)
        } else {
            petImage.load(stage.spriteUrl, loader)
        }
    }

    private fun performRandomWalk() {
        val allowedWidth = (screenWidth * (prefs.horizontalRangePercent / 100f)).toInt().coerceAtLeast(100)
        val minX = screenWidth - allowedWidth - params.width
        val maxX = screenWidth - params.width
        val targetX = Random.nextInt(minX.coerceAtLeast(0), maxX.coerceAtLeast(1))

        petImage.scaleX = if (targetX < params.x) 1f else -1f
        params.x = targetX
        windowManager.updateViewLayout(rootContainer, params)

        ObjectAnimator.ofFloat(petImage, "translationY", 0f, -18f, 0f).apply {
            duration = 450L
            start()
        }
    }

    private fun enterSleep() {
        isSleeping = true
        petImage.alpha = 0.85f
        petImage.rotation = -8f
        showBubble("Zzz... 睡著了")
    }

    fun triggerAnimation(type: String) {
        lastInteractTime = System.currentTimeMillis()
        isSleeping = false
        petImage.alpha = 1.0f
        petImage.rotation = 0f

        val line = PokemonRepository.allLines.find { it.id == prefs.selectedPokemonId }!!
        val stage = line.stages[prefs.getCurrentStageIndex(line)]

        when (type) {
            "skill" -> {
                showBubble("✨ ${stage.signatureSkill}！")
                ObjectAnimator.ofPropertyValuesHolder(
                    petImage,
                    PropertyValuesHolder.ofFloat("scaleX", 1f, 1.25f, 1f),
                    PropertyValuesHolder.ofFloat("scaleY", 1f, 1.25f, 1f)
                ).apply {
                    duration = 500L
                    interpolator = OvershootInterpolator()
                    start()
                }
            }
            "cuddle" -> {
                showBubble("💕 蹭蹭妳～")
                ObjectAnimator.ofFloat(petImage, "rotation", 0f, -12f, 12f, -8f, 8f, 0f).apply {
                    duration = 650L
                    start()
                }
            }
            "tilt" -> {
                showBubble("？ 歪頭看著妳")
                ObjectAnimator.ofFloat(petImage, "rotation", 0f, 16f, 0f).apply {
                    duration = 550L
                    start()
                }
            }
            "yawn" -> {
                showBubble("（打哈欠...）")
                ObjectAnimator.ofFloat(petImage, "scaleY", 1f, 1.15f, 0.92f, 1f).apply {
                    duration = 700L
                    start()
                }
            }
            "walk" -> {
                showBubble("去散步囉！")
                performRandomWalk()
            }
            "fly" -> {
                showBubble("輕盈飛翔～")
                ObjectAnimator.ofFloat(petImage, "translationY", 0f, -65f, 0f).apply {
                    duration = 900L
                    start()
                }
            }
            "sleep" -> enterSleep()
            "stretch" -> {
                showBubble("唔～伸懶腰！")
                ObjectAnimator.ofPropertyValuesHolder(
                    petImage,
                    PropertyValuesHolder.ofFloat("scaleX", 1f, 0.85f, 1.15f, 1f),
                    PropertyValuesHolder.ofFloat("scaleY", 1f, 1.25f, 0.9f, 1f)
                ).apply {
                    duration = 750L
                    start()
                }
            }
        }
    }

    private fun showBubble(text: String) {
        bubbleText.text = text
        bubbleText.visibility = View.VISIBLE
        handler.removeCallbacksAndMessages("hide_bubble")
        handler.postAtTime({ bubbleText.visibility = View.GONE }, "hide_bubble", SystemClock.uptimeMillis() + 2200L)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_UPDATE_CONFIG -> refreshPetAppearance()
            ACTION_RESET_POSITION -> {
                val sizePx = dpToPx(prefs.petSizeDp)
                params.x = screenWidth - sizePx - dpToPx(30)
                params.y = screenHeight - sizePx - dpToPx(180)
                windowManager.updateViewLayout(rootContainer, params)
                showBubble("回到右下角囉！")
            }
            ACTION_PLAY_ANIM -> triggerAnimation(intent.getStringExtra(EXTRA_ANIM_TYPE) ?: "tilt")
        }
        return START_STICKY
    }

    override fun onDestroy() {
        isRunning = false
        handler.removeCallbacksAndMessages(null)
        if (::rootContainer.isInitialized) windowManager.removeView(rootContainer)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?) = null

    private fun dpToPx(dp: Int): Int = (dp * resources.displayMetrics.density).toInt()
}
