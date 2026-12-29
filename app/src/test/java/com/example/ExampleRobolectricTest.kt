package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.ai.AiProvider
import com.example.ai.VoiceCommandParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("Zain Voice AI", appName)
  }

  @Test
  fun `default provider base urls match google ai studio and groq`() {
    assertEquals(
      "https://generativelanguage.googleapis.com/v1beta",
      AiProvider.GOOGLE_AI_STUDIO.defaultBaseUrl
    )
    assertEquals(
      "https://api.groq.com/openai/v1",
      AiProvider.GROQ.defaultBaseUrl
    )
  }

  @Test
  fun `local parser handles roman urdu voice commands`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val parser = VoiceCommandParser(context)

    val wa = parser.parseLocal("Ali ko whatsapp message bhejo Salam dost")
    assertNotNull(wa)
    assertEquals("WHATSAPP", wa?.type)
    assertEquals("Ali", wa?.target)
    assertEquals("Salam dost", wa?.message)

    val torch = parser.parseLocal("flashlight on")
    assertEquals("FLASHLIGHT_ON", torch?.type)

    val mem = parser.parseLocal("yaad rakho mera naam Zain hai")
    assertEquals("SAVE_MEMORY", mem?.type)
    assertEquals("mera naam Zain hai", mem?.message)
  }

  @Test
  fun `main activity launches cleanly`() {
    val activity = Robolectric.buildActivity(MainActivity::class.java).setup().get()
    assertTrue(!activity.isFinishing)
  }
}
