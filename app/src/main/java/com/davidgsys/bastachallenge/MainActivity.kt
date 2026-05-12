package com.davidgsys.bastachallenge

import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.annotation.SuppressLint
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Bundle
import android.os.CountDownTimer
import android.os.VibrationEffect
import android.os.Vibrator
import android.view.View
import android.view.animation.AccelerateDecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.ImageView
import android.widget.LinearLayout
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.davidgsys.bastachallenge.databinding.ActivityMainBinding

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding

    private var isRoundActive = false
    private var isTimerRunning = false
    private var roundScore = 0
    private var timer: CountDownTimer? = null

    // Sound
    private var toneGenerator: ToneGenerator? = null
    private var currentSeconds = 10

    // ── CATEGORIES ──────────────────────────────────────────────────────────────

    data class Category(val emoji: String, val name: String, val templates: List<String>)

    private val categories = listOf(
        Category("🐾", "Animales", listOf(
            "Di un animal que sea {adj}",
            "Nombra un animal de {lugar}",
            "Di un animal que empiece con {letra}"
        )),
        Category("🍕", "Comida", listOf(
            "Di una comida {adj}",
            "Nombra un plato de {lugar}",
            "Di un alimento que empiece con {letra}"
        )),
        Category("🌍", "Países", listOf(
            "Di un país de {continente}",
            "Nombra un país que empiece con {letra}",
            "Di un país con {caracteristica}"
        )),
        Category("🎬", "Películas", listOf(
            "Di una película de {genero}",
            "Nombra una película que empiece con {letra}",
            "Di una película de los {decada}"
        )),
        Category("⚽", "Deportes", listOf(
            "Di un deporte {adj}",
            "Nombra un deporte de {tipo}",
            "Di un deporte que se juegue con {objeto}"
        ))
    )

    private val adjetivos = listOf(
        "nocturno", "peligroso", "gigante", "pequeño", "rápido", "lento",
        "colorido", "silencioso", "ruidoso", "exótico", "salvaje", "amigable",
        "venenoso", "peludo", "brillante", "misterioso", "feroz", "tranquilo"
    )
    private val lugares = listOf(
        "África", "Asia", "el mar", "la selva", "el desierto", "Europa",
        "América", "el Ártico", "Australia", "la montaña", "el río",
        "Colombia", "México", "Japón", "la sabana", "el bosque"
    )
    private val letras = ('A'..'Z').map { it.toString() }
    private val continentes = listOf(
        "Europa", "Asia", "África", "América del Sur", "América del Norte",
        "Oceanía", "Centroamérica", "el Caribe"
    )
    private val caracteristicas = listOf(
        "playa", "mucha nieve", "selva tropical", "desierto", "montañas",
        "islas", "volcanes", "ríos grandes", "historia antigua", "bandera tricolor"
    )
    private val generos = listOf(
        "terror", "comedia", "acción", "ciencia ficción", "romance",
        "animación", "superhéroes", "suspenso", "drama", "aventura",
        "Disney", "Pixar", "Marvel", "musical"
    )
    private val decadas = listOf("80s", "90s", "2000s", "2010s", "70s", "60s")
    private val tiposDeporte = listOf(
        "equipo", "individual", "invierno", "verano", "acuático",
        "combate", "raqueta", "motor", "pelota", "mesa"
    )
    private val objetosDeporte = listOf(
        "pelota", "raqueta", "red", "guantes", "tabla", "bicicleta",
        "arco", "casco", "palo", "disco"
    )

    private val usedChallenges = mutableSetOf<String>()
    private var currentCategory: Category = categories.random()

    // ── LIFECYCLE ───────────────────────────────────────────────────────────────

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        toneGenerator = try {
            ToneGenerator(AudioManager.STREAM_MUSIC, 80)
        } catch (_: Exception) { null }

        setupProgressDots()
        pickNewCategoryAndChallenge()
        updateScoreUI()

        binding.btnStart.setOnClickListener {
            when {
                !isRoundActive -> startRound()             // INICIAR → start round + timer
                isTimerRunning -> onBasta()                 // ¡BASTA! → restart timer, keep challenge
                // If timer ran out, button is disabled, so nothing here
            }
        }

        binding.btnFinish.setOnClickListener {
            if (isRoundActive) endRound()                  // FIN → end round, +1, new challenge
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        timer?.cancel()
        toneGenerator?.release()
        toneGenerator = null
    }

    // ── GAME FLOW ────────────────────────────────────────────────────────────────

    private fun startRound() {
        isRoundActive = true
        isTimerRunning = true
        currentSeconds = 10

        binding.btnStart.text = "¡BASTA!"
        binding.btnStart.background = ContextCompat.getDrawable(this, R.drawable.btn_circle_basta)
        binding.btnGlowRing.background = ContextCompat.getDrawable(this, R.drawable.btn_circle_basta)

        // Show finish button with animation
        binding.btnFinish.visibility = View.VISIBLE
        binding.btnFinish.alpha = 0f
        binding.btnFinish.scaleX = 0.5f
        binding.btnFinish.scaleY = 0.5f
        binding.btnFinish.animate()
            .alpha(1f).scaleX(1f).scaleY(1f)
            .setDuration(300)
            .setInterpolator(OvershootInterpolator(2f))
            .start()

        animateButtonPop()
        startTimer()
    }

    private fun onBasta() {
        // ¡BASTA! → restart timer from 10, same challenge, same round
        timer?.cancel()
        currentSeconds = 10
        resetTimerUI()
        animateButtonPop()
        vibrateSuccess()
        startTimer()
    }

    private fun onTimerExpired() {
        // Timer ran out → round is over, disable BASTA, wait for FIN
        isTimerRunning = false
        binding.btnStart.text = "⏰"
        binding.btnStart.background = ContextCompat.getDrawable(this, R.drawable.btn_circle_red)
        binding.btnGlowRing.background = ContextCompat.getDrawable(this, R.drawable.btn_circle_red)
        binding.btnStart.alpha = 0.5f
        playLoseSound()
        vibrateTimeout()
    }

    private fun endRound() {
        isRoundActive = false
        isTimerRunning = false
        timer?.cancel()
        currentSeconds = 10

        roundScore++

        updateScoreUI()
        resetTimerUI()

        // Hide finish button
        binding.btnFinish.animate()
            .alpha(0f).scaleX(0.5f).scaleY(0.5f)
            .setDuration(200)
            .withEndAction { binding.btnFinish.visibility = View.GONE }
            .start()

        binding.btnStart.text = "INICIAR"
        binding.btnStart.alpha = 1f
        binding.btnStart.background = ContextCompat.getDrawable(this, R.drawable.btn_circle_red)
        binding.btnGlowRing.background = ContextCompat.getDrawable(this, R.drawable.btn_circle_red)

        // New challenge for next round
        pickNewCategoryAndChallenge()
        animateChallengeCard()
    }

    private fun generateChallenge(cat: Category): String {
        var attempts = 0
        while (attempts < 200) {
            val template = cat.templates.random()
            val challenge = fillTemplate(template)
            if (challenge !in usedChallenges) {
                usedChallenges.add(challenge)
                return challenge
            }
            attempts++
        }
        // If somehow exhausted, clear history and start fresh
        usedChallenges.clear()
        val template = cat.templates.random()
        val challenge = fillTemplate(template)
        usedChallenges.add(challenge)
        return challenge
    }

    private fun fillTemplate(template: String): String {
        return when {
            "{adj}" in template -> template.replace("{adj}", adjetivos.random())
            "{lugar}" in template -> template.replace("{lugar}", lugares.random())
            "{letra}" in template -> template.replace("{letra}", letras.random())
            "{continente}" in template -> template.replace("{continente}", continentes.random())
            "{caracteristica}" in template -> template.replace("{caracteristica}", caracteristicas.random())
            "{genero}" in template -> template.replace("{genero}", generos.random())
            "{decada}" in template -> template.replace("{decada}", decadas.random())
            "{tipo}" in template -> template.replace("{tipo}", tiposDeporte.random())
            "{objeto}" in template -> template.replace("{objeto}", objetosDeporte.random())
            else -> template
        }
    }

    private fun pickNewCategoryAndChallenge() {
        currentCategory = categories.random()
        val challenge = generateChallenge(currentCategory)

        binding.txtCategory.text = "${currentCategory.emoji} ${currentCategory.name}"
        binding.txtChallengeEmoji.text = currentCategory.emoji
        binding.txtChallenge.text = challenge
    }

    // ── TIMER ────────────────────────────────────────────────────────────────────

    private fun startTimer() {
        timer = object : CountDownTimer(10_000, 1_000) {
            override fun onTick(millisUntilFinished: Long) {
                currentSeconds = (millisUntilFinished / 1000).toInt()
                binding.txtTimer.text = currentSeconds.toString()
                updateProgressDots(currentSeconds)
                updateTimerColor(currentSeconds)
                animateTimerTick()
                playTickSound()
            }

            override fun onFinish() {
                binding.txtTimer.text = "0"
                updateProgressDots(0)
                onTimerExpired()
            }
        }.start()
    }

    private fun updateTimerColor(seconds: Int) {
        val color = when {
            seconds > 6 -> ContextCompat.getColor(this, R.color.white)
            seconds > 3 -> ContextCompat.getColor(this, R.color.accent_orange)
            else -> ContextCompat.getColor(this, R.color.accent_red)
        }
        binding.txtTimer.setTextColor(color)
    }

    private fun resetTimerUI() {
        binding.txtTimer.text = "10"
        binding.txtTimer.setTextColor(ContextCompat.getColor(this, R.color.white))
        updateProgressDots(10)
    }

    // ── SCORE ────────────────────────────────────────────────────────────────────

    @SuppressLint("SetTextI18n")
    private fun updateScoreUI() {
        binding.txtScore.text = roundScore.toString()

        val scaleX = ObjectAnimator.ofFloat(binding.txtScore, "scaleX", 1.4f, 1f)
        val scaleY = ObjectAnimator.ofFloat(binding.txtScore, "scaleY", 1.4f, 1f)
        AnimatorSet().apply {
            playTogether(scaleX, scaleY)
            duration = 300
            interpolator = OvershootInterpolator()
            start()
        }
    }

    // ── PROGRESS DOTS ────────────────────────────────────────────────────────────

    private fun setupProgressDots() {
        val container = binding.progressDots
        container.removeAllViews()
        for (i in 0 until 10) {
            val dot = ImageView(this).apply {
                val params = LinearLayout.LayoutParams(16, 16).apply {
                    setMargins(5, 0, 5, 0)
                }
                layoutParams = params
                setImageResource(R.drawable.timer_glow_bg)
                alpha = 1f
            }
            container.addView(dot)
        }
    }

    private fun updateProgressDots(seconds: Int) {
        val container = binding.progressDots
        for (i in 0 until container.childCount) {
            val dot = container.getChildAt(i) as? ImageView ?: continue
            dot.alpha = if (i < seconds) 1f else 0.2f
        }
    }

    // ── ANIMATIONS ───────────────────────────────────────────────────────────────

    private fun animateButtonPop() {
        val scaleX = ObjectAnimator.ofFloat(binding.btnStart, "scaleX", 0.88f, 1f)
        val scaleY = ObjectAnimator.ofFloat(binding.btnStart, "scaleY", 0.88f, 1f)
        AnimatorSet().apply {
            playTogether(scaleX, scaleY)
            duration = 350
            interpolator = OvershootInterpolator(2.5f)
            start()
        }
    }

    private fun animateTimerTick() {
        val scaleX = ObjectAnimator.ofFloat(binding.txtTimer, "scaleX", 1.15f, 1f)
        val scaleY = ObjectAnimator.ofFloat(binding.txtTimer, "scaleY", 1.15f, 1f)
        AnimatorSet().apply {
            playTogether(scaleX, scaleY)
            duration = 250
            interpolator = AccelerateDecelerateInterpolator()
            start()
        }
    }

    private fun animateChallengeCard() {
        binding.challengeCard.apply {
            alpha = 0f
            translationY = 30f
            animate()
                .alpha(1f)
                .translationY(0f)
                .setDuration(400)
                .setInterpolator(OvershootInterpolator(1.5f))
                .start()
        }
    }

    // ── VIBRATION ────────────────────────────────────────────────────────────────

    @Suppress("DEPRECATION")
    private fun vibrateSuccess() {
        val vibrator = getSystemService(VIBRATOR_SERVICE) as? Vibrator ?: return
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            vibrator.vibrate(VibrationEffect.createOneShot(80, VibrationEffect.DEFAULT_AMPLITUDE))
        } else {
            vibrator.vibrate(80)
        }
    }

    @Suppress("DEPRECATION")
    private fun vibrateTimeout() {
        val vibrator = getSystemService(VIBRATOR_SERVICE) as? Vibrator ?: return
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            vibrator.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 120, 80, 120), -1))
        } else {
            vibrator.vibrate(longArrayOf(0, 120, 80, 120), -1)
        }
    }

    // ── SOUND ─────────────────────────────────────────────────────────────────────

    private fun playTickSound() {
        toneGenerator?.startTone(ToneGenerator.TONE_PROP_BEEP, 80)
    }

    private fun playLoseSound() {
        toneGenerator?.startTone(ToneGenerator.TONE_CDMA_ABBR_ALERT, 500)
    }
}