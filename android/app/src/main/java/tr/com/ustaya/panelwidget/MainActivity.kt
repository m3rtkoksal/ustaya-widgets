package tr.com.ustaya.panelwidget

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.appwidget.updateAll
import kotlinx.coroutines.launch

private val Brand = Color(0xFFEA580C)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val scheme = if (isSystemInDarkTheme()) {
                darkColorScheme(primary = Brand, background = Color(0xFF0A0F1C), surface = Color(0xFF0A0F1C))
            } else {
                lightColorScheme(primary = Brand, background = Color(0xFFF5F6F9), surface = Color(0xFFF5F6F9))
            }
            MaterialTheme(colorScheme = scheme) {
                Surface(Modifier.fillMaxSize()) { Screen() }
            }
        }
    }
}

@Composable
private fun Screen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var signedInAs by remember { mutableStateOf(Session.email(context)?.takeIf { Session.token(context) != null }) }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("Ustaya Panel", fontSize = 26.sp, fontWeight = FontWeight.ExtraBold)

        val current = signedInAs
        if (current != null) {
            Text("Giriş yapıldı: $current", fontSize = 15.sp)
            Text(
                "Ana ekrana uzun bas, Widget'lar'dan \"Ustaya Bugün\"ü ekle. Sayılar 30 dakikada bir kendiliğinden yenilenir.",
                fontSize = 14.sp,
            )
            Button(
                onClick = {
                    busy = true
                    scope.launch {
                        UstayaWidget().updateAll(context)
                        busy = false
                        message = "Widget yenilendi."
                    }
                },
                enabled = !busy,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = Brand, contentColor = Color.White),
            ) { Text("Widget'ı şimdi yenile") }
            OutlinedButton(
                onClick = {
                    Session.clear(context)
                    signedInAs = null
                    message = null
                    scope.launch { UstayaWidget().updateAll(context) }
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Çıkış yap") }
        } else {
            Text("Widget'ın sayıları gösterebilmesi için panel hesabınla bir kez giriş yap. Şifren telefonda saklanmaz.", fontSize = 14.sp)
            OutlinedTextField(
                value = email,
                onValueChange = { email = it },
                label = { Text("E-posta") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                label = { Text("Şifre") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                modifier = Modifier.fillMaxWidth(),
            )
            Button(
                onClick = {
                    busy = true
                    message = null
                    val typedEmail = email.trim()
                    val typedPassword = password
                    scope.launch {
                        try {
                            val result = Api.login(typedEmail, typedPassword)
                            if (result.role != "ADMIN" && result.role != "VIEWER") {
                                message = "Bu hesap panele giremiyor."
                            } else {
                                Session.save(context, result.token, typedEmail)
                                signedInAs = typedEmail
                                password = ""
                                UstayaWidget().updateAll(context)
                            }
                        } catch (e: ApiException) {
                            message = e.message
                        } finally {
                            busy = false
                        }
                    }
                },
                enabled = !busy && email.isNotBlank() && password.isNotEmpty(),
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = Brand, contentColor = Color.White),
            ) { Text(if (busy) "Giriş yapılıyor…" else "Giriş yap") }
        }

        message?.let { Text(it, fontSize = 14.sp) }
    }
}
