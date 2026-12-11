package app.totality.ui

import android.content.Context
import android.content.Intent
import androidx.core.net.toUri
import android.graphics.drawable.Drawable
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import app.totality.Browsers
import app.totality.Policy
import app.totality.SessionFormat
import app.totality.SessionState

/**
 * Every screen goes dark: the eclipse, the time left, the few apps that stay
 * usable, a way to call, and the 3-second hold to end early.
 */
@Composable
fun DarkScreen(
    state: SessionState.Active,
    allowedPackages: List<String>,
    domains: List<String>,
    error: String?,
    onEndEarly: () -> Unit,
) {
    val context = LocalContext.current
    Column(
        Modifier
            .fillMaxSize()
            .background(Brand.Umbra)
            .systemBarsPadding()
            .padding(horizontal = 24.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        LiveEclipse(state.elapsedFraction.toFloat(), Modifier.widthIn(max = 260.dp).fillMaxWidth(0.62f))
        Spacer(Modifier.height(28.dp))
        Text(
            SessionFormat.remaining(state.remainingMs),
            style = TextStyle(fontFamily = Fonts.Mono, fontSize = 64.sp, letterSpacing = (-2).sp, color = Brand.Corona),
        )
        Text(
            "Everything off. Back at ${SessionFormat.clock(state.endsAt)}.",
            Modifier.padding(top = 8.dp),
            style = TextStyle(fontFamily = Fonts.Body, fontSize = 16.sp, color = Brand.HalfLight),
        )

        Spacer(Modifier.height(40.dp))
        StillOn(context, allowedPackages)
        SitesOn(context, domains)

        Spacer(Modifier.height(36.dp))
        HoldToEnd(onEndEarly)
        if (error != null) {
            Text(
                error,
                Modifier.padding(top = 16.dp),
                style = TextStyle(fontFamily = Fonts.Body, fontSize = 13.sp, color = Brand.Corona, textAlign = TextAlign.Center),
            )
        }
    }
}

/** Phone first, then the user's allowed apps: the only way out of the dark. */
@Composable
private fun StillOn(context: Context, allowedPackages: List<String>) {
    val entries = remember(allowedPackages) {
        buildList {
            Policy.dialerPackage(context)?.let { pkg ->
                add(Entry("Phone", context.iconOf(pkg), Policy.dialIntent()))
            }
            allowedPackages.forEach { pkg ->
                val launch = context.packageManager.getLaunchIntentForPackage(pkg) ?: return@forEach
                add(Entry(context.labelOf(pkg), context.iconOf(pkg), launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)))
            }
        }
    }
    if (entries.isEmpty()) return
    Row(
        Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        entries.forEach { e ->
            Column(
                Modifier
                    .clip(CircleShape)
                    .clickable { context.startActivity(e.intent) }
                    .padding(6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                e.icon?.let {
                    Image(it.toBitmap(96, 96).asImageBitmap(), contentDescription = null, Modifier.size(44.dp))
                }
                Text(
                    e.label,
                    Modifier.padding(top = 6.dp).widthIn(max = 72.dp),
                    style = TextStyle(fontFamily = Fonts.Body, fontSize = 12.sp, color = Brand.HalfLight, textAlign = TextAlign.Center),
                    maxLines = 1,
                )
            }
        }
    }
}

/** The allowed sites, opened in a browser Totality can check. */
@Composable
private fun SitesOn(context: Context, domains: List<String>) {
    if (domains.isEmpty()) return
    val browser = remember { Browsers.preferred(context) } ?: return
    Row(
        Modifier.padding(top = 20.dp).horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        domains.forEach { d ->
            Text(
                d,
                Modifier
                    .clip(CircleShape)
                    .border(1.dp, Brand.Penumbra, CircleShape)
                    .clickable {
                        context.startActivity(
                            Intent(Intent.ACTION_VIEW, "https://$d/".toUri())
                                .setPackage(browser)
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                        )
                    }
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                style = TextStyle(fontFamily = Fonts.Body, fontSize = 13.sp, color = Brand.Corona),
            )
        }
    }
}

private data class Entry(val label: String, val icon: Drawable?, val intent: Intent)

fun Context.labelOf(pkg: String): String = runCatching {
    packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString()
}.getOrDefault(pkg)

fun Context.iconOf(pkg: String): Drawable? = runCatching { packageManager.getApplicationIcon(pkg) }.getOrNull()
