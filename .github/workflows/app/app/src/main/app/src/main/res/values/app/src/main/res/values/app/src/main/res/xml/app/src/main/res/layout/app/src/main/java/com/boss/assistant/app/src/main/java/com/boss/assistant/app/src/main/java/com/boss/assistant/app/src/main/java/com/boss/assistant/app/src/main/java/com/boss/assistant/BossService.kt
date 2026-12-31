package com.boss.assistant

import android.app.*
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.provider.AlarmClock
import android.provider.ContactsContract
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.app.AlarmManager
import android.app.PendingIntent
import java.util.*

class BossService : Service(), RecognitionListener {
    companion object {
        var instance: BossService? = null
    }

    private var recognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var waitingForCommand = false
    private var reminderCount = 1

    override fun onCreate() {
        super.onCreate()
        instance = this
        tts = TextToSpeech(this) { if (it == TextToSpeech.SUCCESS) {
            tts?.language = Locale("hi", "IN")
        }}
        setupRecognizer()
        startListening()
    }

    private fun setupRecognizer() {
        recognizer = SpeechRecognizer.createSpeechRecognizer(this)
        recognizer?.setRecognitionListener(this)
    }

    private fun startListening() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "hi-IN")
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        }
        recognizer?.startListening(intent)
    }

    fun speak(msg: String) {
        tts?.speak(msg, TextToSpeech.QUEUE_FLUSH, null, "boss")
    }

    override fun onPartialResults(partialResults: Bundle?) {
        val text = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.lowercase() ?: return
        if (text.contains("boss") || text.contains("malik")) {
            if (!waitingForCommand) {
                waitingForCommand = true
                speak("Haan Malik, boliye")
            }
        }
    }

    override fun onResults(results: Bundle?) {
        val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.lowercase() ?: ""
        if (text.isNotBlank()) handleCommand(text)
        waitingForCommand = false
        startListening()
    }

    private fun handleCommand(cmdRaw: String) {
        val cmd = cmdRaw.replace("boss", "").replace("malik", "").trim()
        when {
            cmd.contains("call") || cmd.contains("कॉल") || cmd.contains("فون") -> makeCall(cmd)
            cmd.contains("whatsapp") || cmd.contains("واٹس") -> sendWhatsApp(cmd)
            cmd.contains("navigate") || cmd.contains("map") || cmd.contains("چلو") || cmd.contains("जाओ") -> navigate(cmd)
            cmd.contains("play") || cmd.contains("song") || cmd.contains("गाना") || cmd.contains("گانا") -> playMedia(cmd)
            cmd.contains("remind") || cmd.contains("yaad") || cmd.contains("याद") || cmd.contains("یاد") -> setReminder(cmd)
            cmd.contains("alarm") || cmd.contains("अलार्म") -> setAlarm(cmd)
            cmd.contains("open") || cmd.contains("kholo") || cmd.contains("खोलो") -> openApp(cmd)
            else -> speak("Samajh nahi aaya Malik, phir se boliye")
        }
    }

    private fun makeCall(cmd: String) {
        val name = cmd.replace("call", "").replace("karo", "").trim()
        val uri = Uri.withAppendedPath(ContactsContract.CommonDataKinds.Phone.CONTENT_FILTER_URI, Uri.encode(name))
        contentResolver.query(uri, null, null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                val num = c.getString(c.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.NUMBER))
                startActivity(Intent(Intent.ACTION_CALL, Uri.parse("tel:$num")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                speak("Calling $name")
            } else speak("Contact nahi mila")
        }
    }

    private fun sendWhatsApp(cmd: String) {
        val parts = cmd.replace("whatsapp", "").replace("message", "").replace("bhejo", "").trim().split(" ")
        val name = parts.firstOrNull() ?: return
        val msg = parts.drop(1).joinToString(" ")
        val uri = Uri.withAppendedPath(ContactsContract.CommonDataKinds.Phone.CONTENT_FILTER_URI, Uri.encode(name))
        contentResolver.query(uri, null, null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                val num = c.getString(c.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.NUMBER)).replace(" ", "")
                val url = "https://wa.me/$num?text=${Uri.encode(msg)}"
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                speak("WhatsApp khul raha hai $name ke liye")
            }
        }
    }

    private fun navigate(cmd: String) {
        val place = cmd.replace("navigate", "").replace("map", "").replace("to", "").replace("chalo", "").trim()
        val uri = Uri.parse("google.navigation:q=${Uri.encode(place)}")
        startActivity(Intent(Intent.ACTION_VIEW, uri).setPackage("com.google.android.apps.maps").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        speak("Navigation start $place")
    }

    private fun playMedia(cmd: String) {
        val q = cmd.replace("play", "").replace("song", "").trim()
        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/results?search_query=${Uri.encode(q)}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        speak("Playing $q")
    }

    private fun setReminder(cmd: String) {
        val mins = Regex("(\\d+)\\s*(minute|min|मिनट|منٹ)").find(cmd)?.groupValues?.get(1)?.toIntOrNull() ?: 1
        val time = System.currentTimeMillis() + mins * 60 * 1000
        val i = Intent(this, ReminderReceiver::class.java).putExtra("reminder_text", cmd)
        val pi = PendingIntent.getBroadcast(this, reminderCount++, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val am = getSystemService(ALARM_SERVICE) as AlarmManager
        am.setExact(AlarmManager.RTC_WAKEUP, time, pi)
        speak("Reminder set for $mins minutes")
    }

    private fun setAlarm(cmd: String) {
        val i = Intent(AlarmClock.ACTION_SET_ALARM).apply {
            putExtra(AlarmClock.EXTRA_MESSAGE, "Boss Alarm")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        startActivity(i)
        speak("Alarm screen khol raha hoon")
    }

    private fun openApp(cmd: String) {
        val appName = cmd.replace("open", "").replace("kholo", "").trim()
        val pm = packageManager
        val pkgs = pm.getInstalledApplications(0)
        val match = pkgs.find { pm.getApplicationLabel(it).toString().lowercase().contains(appName) }
        if (match != null) {
            startActivity(pm.getLaunchIntentForPackage(match.packageName)?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            speak("Opening $appName")
        } else speak("App nahi mila")
    }

    override fun onError(error: Int) { startListening() }
    override fun onReadyForSpeech(params: Bundle?) {}
    override fun onBeginningOfSpeech() {}
    override fun onRmsChanged(rmsdB: Float) {}
    override fun onBufferReceived(buffer: ByteArray?) {}
    override fun onEndOfSpeech() {}
    override fun onEvent(eventType: Int, params: Bundle?) {}

    override fun onDestroy() {
        recognizer?.destroy()
        tts?.shutdown()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
