package com.game.slaprunner3d.ui

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import com.game.slaprunner3d.R
import com.game.slaprunner3d.audio.AudioPrefs
import com.game.slaprunner3d.audio.GameAudioManager

class MenuActivity : AppCompatActivity() {

    private lateinit var audioManager: GameAudioManager
    private lateinit var tvBestScore: TextView
    private lateinit var tvChaserStatus: TextView
    private lateinit var slapSlotsContainer: LinearLayout

    private var pickingForChaser = true
    private var pickingSlapSlotIndex = 0

    private val slotStatusViews = mutableListOf<TextView>()

    private val audioPickerLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri == null) return@registerForActivityResult
        val result = AudioPrefs.importAudioFromUri(
            context = this,
            uri = uri,
            isChaser = pickingForChaser,
            slotIndex = pickingSlapSlotIndex
        )
        Toast.makeText(this, result.message, Toast.LENGTH_LONG).show()
        refreshAudioStatusUI()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_menu)

        audioManager = GameAudioManager(this)

        tvBestScore = findViewById(R.id.tvBestScore)
        tvChaserStatus = findViewById(R.id.tvChaserAudioStatus)
        slapSlotsContainer = findViewById(R.id.slapSlotsContainer)

        findViewById<Button>(R.id.btnPlay).setOnClickListener {
            audioManager.release()
            startActivity(Intent(this, GameActivity::class.java))
        }

        findViewById<Button>(R.id.btnPickChaserAudio).setOnClickListener {
            pickingForChaser = true
            audioPickerLauncher.launch(arrayOf("audio/mpeg", "audio/*"))
        }

        findViewById<Button>(R.id.btnPlayChaserAudio).setOnClickListener {
            audioManager.playChaserVoice()
        }

        findViewById<Button>(R.id.btnClearChaserAudio).setOnClickListener {
            AudioPrefs.clearChaserAudio(this)
            audioManager.stopChaser()
            refreshAudioStatusUI()
            Toast.makeText(this, "Chaser audio cleared", Toast.LENGTH_SHORT).show()
        }

        buildSlapVoiceSlots()
        refreshAudioStatusUI()
    }

    private fun buildSlapVoiceSlots() {
        slapSlotsContainer.removeAllViews()
        slotStatusViews.clear()
        val inflater = LayoutInflater.from(this)

        for (index in 0 until AudioPrefs.SLAP_SLOT_COUNT) {
            val row = inflater.inflate(R.layout.item_slap_audio_slot, slapSlotsContainer, false)
            val tvTitle = row.findViewById<TextView>(R.id.tvSlotTitle)
            val tvStatus = row.findViewById<TextView>(R.id.tvSlotStatus)
            val btnPick = row.findViewById<Button>(R.id.btnPickSlot)
            val btnPlay = row.findViewById<Button>(R.id.btnPlaySlot)
            val btnClear = row.findViewById<Button>(R.id.btnClearSlot)

            tvTitle.text = "Slap Voice ${index + 1}"
            slotStatusViews.add(tvStatus)

            btnPick.setOnClickListener {
                pickingForChaser = false
                pickingSlapSlotIndex = index
                audioPickerLauncher.launch(arrayOf("audio/mpeg", "audio/*"))
            }

            btnPlay.setOnClickListener {
                audioManager.playSlapVoice(specificSlotIndex = index)
            }

            btnClear.setOnClickListener {
                AudioPrefs.clearSlapAudio(this, index)
                audioManager.stopSlap()
                refreshAudioStatusUI()
                Toast.makeText(this, "Slap Voice ${index + 1} cleared", Toast.LENGTH_SHORT).show()
            }

            slapSlotsContainer.addView(row)
        }
    }

    private fun refreshAudioStatusUI() {
        tvBestScore.text = "Best Slaps: ${AudioPrefs.getBestScore(this)}"

        val chaserInfo = AudioPrefs.getChaserDisplayInfo(this)
        tvChaserStatus.text = chaserInfo ?: getString(R.string.no_audio_set)

        for (index in 0 until AudioPrefs.SLAP_SLOT_COUNT) {
            val info = AudioPrefs.getSlapDisplayInfo(this, index)
            slotStatusViews[index].text = info ?: getString(R.string.no_audio_set)
        }
    }

    override fun onResume() {
        super.onResume()
        refreshAudioStatusUI()
    }

    override fun onDestroy() {
        super.onDestroy()
        audioManager.release()
    }
}
