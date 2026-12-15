package tr.com.ustaya.panelwidget

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.Action
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider as SingleColor
import kotlinx.coroutines.withTimeoutOrNull
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class UstayaWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget = UstayaWidget()
}

private sealed interface WidgetState {
    data object SignedOut : WidgetState
    data class Ready(val stats: Stats?) : WidgetState
}

// Ustaya tasarım sistemi renkleri (açık, koyu).
private val ink = ColorProvider(Color(0xFF0F1729), Color(0xFFF1F4F9))
private val muted = ColorProvider(Color(0xFF5F687C), Color(0xFF9AA3B7))
private val white = SingleColor(Color.White)
private val navyMuted = SingleColor(Color(0xFFAAB3C5))
private val orangeOnNavy = SingleColor(Color(0xFFFB923C))

class UstayaWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val state = load(context)
        val open = openPanel(context)
        val signIn = actionStartActivity(Intent(context, MainActivity::class.java))
        provideContent {
            when (state) {
                WidgetState.SignedOut -> SignedOut(signIn)
                is WidgetState.Ready -> Content(state.stats, open)
            }
        }
    }

    private suspend fun load(context: Context): WidgetState {
        val token = Session.token(context) ?: return WidgetState.SignedOut
        return try {
            val fresh = withTimeoutOrNull(25_000) { Api.stats(token) }
            if (fresh != null) Session.cacheStats(context, fresh)
            WidgetState.Ready(fresh ?: Session.cachedStats(context))
        } catch (e: ApiException) {
            if (e.status == 401 || e.status == 403) {
                Session.clear(context)
                WidgetState.SignedOut
            } else {
                WidgetState.Ready(Session.cachedStats(context))
            }
        }
    }

    /** Paneli Brave'de açar; Brave yoksa varsayılan tarayıcıda. */
    private fun openPanel(context: Context): Action {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(PANEL_URL)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (isInstalled(context, BRAVE)) intent.setPackage(BRAVE)
        return actionStartActivity(intent)
    }

    private fun isInstalled(context: Context, pkg: String): Boolean = try {
        context.packageManager.getPackageInfo(pkg, 0)
        true
    } catch (e: PackageManager.NameNotFoundException) {
        false
    }

    private companion object {
        const val BRAVE = "com.brave.browser"
    }
}

private fun n(value: Int?): String = value?.let { String.format(Locale("tr", "TR"), "%,d", it) } ?: "—"

private fun todayLabel(): String =
    SimpleDateFormat("EEE d MMM", Locale("tr", "TR")).format(Date())

private fun style(size: TextUnit, color: androidx.glance.unit.ColorProvider, bold: Boolean = true) =
    TextStyle(color = color, fontSize = size, fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium)

@Composable
private fun Logo(size: Dp) {
    Image(ImageProvider(R.drawable.ic_ustaya), contentDescription = "Ustaya", modifier = GlanceModifier.size(size))
}

@Composable
private fun SignedOut(signIn: Action) {
    Column(
        GlanceModifier.fillMaxSize().background(ImageProvider(R.drawable.bg_navy)).padding(18.dp).clickable(signIn),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Logo(28.dp)
            Spacer(GlanceModifier.width(8.dp))
            Text("Ustaya", style = style(15.sp, white), maxLines = 1)
        }
        Spacer(GlanceModifier.defaultWeight())
        Text("Giriş yap", style = style(20.sp, white), maxLines = 1)
        Text("Sayılar için panele bir kez giriş yap", style = style(13.sp, navyMuted, bold = false), maxLines = 2)
    }
}

@Composable
private fun Content(stats: Stats?, open: Action) {
    val size = LocalSize.current
    when {
        size.width >= 250.dp && size.height >= 300.dp -> Large(stats, open, roomy = size.height >= 360.dp)
        size.width >= 250.dp -> Wide(stats, open)
        else -> Small(stats, open)
    }
}

@Composable
private fun Small(s: Stats?, open: Action) {
    Column(GlanceModifier.fillMaxSize().background(ImageProvider(R.drawable.bg_navy)).padding(14.dp).clickable(open)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Logo(24.dp)
            Spacer(GlanceModifier.width(8.dp))
            Text("Bugün", style = style(14.sp, white), maxLines = 1)
        }
        Spacer(GlanceModifier.defaultWeight())
        Text(n(s?.unquoted), style = style(42.sp, white), maxLines = 1)
        Text("teklifsiz iş", style = style(13.sp, white), maxLines = 1)
        Text("${n(s?.quotesGiven)} teklif verildi", style = style(12.sp, navyMuted, bold = false), maxLines = 1)
        Text("${n(s?.salesToday)} satış", style = style(12.sp, orangeOnNavy), maxLines = 1)
    }
}

@Composable
private fun Wide(s: Stats?, open: Action) {
    Row(GlanceModifier.fillMaxSize().background(ImageProvider(R.drawable.bg_widget)).clickable(open)) {
        Column(GlanceModifier.width(148.dp).fillMaxHeight().background(ImageProvider(R.drawable.bg_navy)).padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Logo(28.dp)
                Spacer(GlanceModifier.width(8.dp))
                Text("Bugün", style = style(15.sp, white), maxLines = 1)
            }
            Spacer(GlanceModifier.defaultWeight())
            Text(n(s?.unquoted), style = style(36.sp, white), maxLines = 1)
            Text("teklifsiz iş", style = style(13.sp, white), maxLines = 1)
            Text("${n(s?.quotesGiven)} teklif verildi", style = style(12.sp, navyMuted, bold = false), maxLines = 1)
            Text("${n(s?.salesToday)} satış", style = style(12.sp, orangeOnNavy), maxLines = 1)
        }
        Column(GlanceModifier.defaultWeight().fillMaxHeight().padding(12.dp)) {
            CardRow("Toplam üye" to s?.members, "Açılan iş" to s?.jobsOpened, GlanceModifier.defaultWeight(), small = true)
            Spacer(GlanceModifier.height(8.dp))
            CardRow("Yeni müşteri" to s?.customersJoined, "Yeni usta" to s?.craftsmenJoined, GlanceModifier.defaultWeight(), small = true)
        }
    }
}

@Composable
private fun Large(s: Stats?, open: Action, roomy: Boolean) {
    Column(GlanceModifier.fillMaxSize().background(ImageProvider(R.drawable.bg_widget)).clickable(open)) {
        Column(GlanceModifier.fillMaxWidth().background(ImageProvider(R.drawable.bg_navy)).padding(horizontal = 20.dp, vertical = 16.dp)) {
            Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Logo(32.dp)
                Spacer(GlanceModifier.width(10.dp))
                Text("Bugün", style = style(17.sp, white), maxLines = 1, modifier = GlanceModifier.defaultWeight())
                Text(todayLabel(), style = style(13.sp, navyMuted, bold = false), maxLines = 1)
            }
            Spacer(GlanceModifier.height(10.dp))
            Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(n(s?.unquoted), style = style(44.sp, white), maxLines = 1)
                Spacer(GlanceModifier.width(12.dp))
                Column(GlanceModifier.defaultWeight()) {
                    Text("teklifsiz iş", style = style(15.sp, white), maxLines = 1)
                    Spacer(GlanceModifier.height(4.dp))
                    Box(GlanceModifier.background(ImageProvider(R.drawable.bg_pill)).padding(horizontal = 10.dp, vertical = 3.dp)) {
                        Text("Teklif bekliyor", style = style(11.sp, white), maxLines = 1)
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(n(s?.salesToday), style = style(22.sp, white), maxLines = 1)
                        Spacer(GlanceModifier.width(4.dp))
                        Text("satış", style = style(13.sp, navyMuted, bold = false), maxLines = 1)
                    }
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(n(s?.quotesGiven), style = style(22.sp, white), maxLines = 1)
                        Spacer(GlanceModifier.width(4.dp))
                        Text("teklif", style = style(13.sp, navyMuted, bold = false), maxLines = 1)
                    }
                }
            }
        }
        Column(GlanceModifier.fillMaxWidth().defaultWeight().padding(horizontal = 14.dp, vertical = 12.dp)) {
            CardRow("Toplam üye" to s?.members, "Açılan iş" to s?.jobsOpened, GlanceModifier.defaultWeight())
            Spacer(GlanceModifier.height(8.dp))
            CardRow("Yeni müşteri" to s?.customersJoined, "Yeni usta" to s?.craftsmenJoined, GlanceModifier.defaultWeight())
            if (roomy) {
                Spacer(GlanceModifier.height(8.dp))
                CardRow("Tamamlanan iş" to s?.jobsCompleted, "İptal edilen" to s?.jobsCancelled, GlanceModifier.defaultWeight())
            }
        }
    }
}

@Composable
private fun CardRow(a: Pair<String, Int?>, b: Pair<String, Int?>, modifier: GlanceModifier, small: Boolean = false) {
    Row(modifier.fillMaxWidth()) {
        StatCard(a.first, a.second, GlanceModifier.defaultWeight().fillMaxHeight(), small)
        Spacer(GlanceModifier.width(8.dp))
        StatCard(b.first, b.second, GlanceModifier.defaultWeight().fillMaxHeight(), small)
    }
}

@Composable
private fun StatCard(label: String, value: Int?, modifier: GlanceModifier, small: Boolean) {
    Column(
        modifier.background(ImageProvider(R.drawable.bg_card)).padding(horizontal = if (small) 10.dp else 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        Text(n(value), style = style(if (small) 19.sp else 21.sp, ink), maxLines = 1)
        Text(label, style = style(if (small) 11.sp else 12.sp, muted, bold = false), maxLines = 1)
    }
}
