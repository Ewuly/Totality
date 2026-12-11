package app.totality.ui

import android.content.Intent
import android.graphics.drawable.Drawable
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.maxLengthReject
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.then
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import app.totality.Browsers
import app.totality.Durations
import app.totality.Sites
import app.totality.SessionFormat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.withContext
import java.time.Instant

// ---- Shared pieces ------------------------------------------------------------

private val H1 = TextStyle(fontFamily = Fonts.Heading, fontSize = 30.sp, lineHeight = 34.sp, letterSpacing = (-0.6).sp, color = Brand.Umbra, textAlign = TextAlign.Center)
private val Lead = TextStyle(fontFamily = Fonts.Body, fontSize = 17.sp, lineHeight = 24.sp, color = Brand.Umbra, textAlign = TextAlign.Center)
private val Muted = TextStyle(fontFamily = Fonts.Body, fontSize = 14.sp, lineHeight = 20.sp, color = Brand.Muted, textAlign = TextAlign.Center)
private val Label = TextStyle(fontFamily = Fonts.Body, fontSize = 15.sp, color = Brand.Umbra)

@Composable
private fun Page(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .background(Brand.Daylight)
            .systemBarsPadding()
            .padding(horizontal = 28.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        content = content,
    )
}

@Composable
fun PrimaryButton(text: String, onClick: () -> Unit, enabled: Boolean = true, big: Boolean = false) {
    Box(
        Modifier
            .clip(CircleShape)
            .background(if (enabled) Brand.Umbra else Brand.HalfLight)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = if (big) 40.dp else 28.dp, vertical = if (big) 20.dp else 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            style = if (big) TextStyle(fontFamily = Fonts.Heading, fontSize = 22.sp, letterSpacing = (-0.4).sp, color = Brand.Corona)
            else TextStyle(fontFamily = Fonts.Body, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, color = Brand.Corona),
        )
    }
}

@Composable
private fun TextLink(text: String, onClick: () -> Unit) {
    Text(
        text,
        Modifier.clip(CircleShape).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 10.dp, vertical = 8.dp),
        style = Label.copy(textDecoration = TextDecoration.Underline),
    )
}

@Composable
private fun ErrorText(error: String?, onDismiss: (() -> Unit)? = null) {
    if (error == null) return
    Text(
        error,
        Modifier
            .padding(top = 16.dp)
            .then(if (onDismiss != null) Modifier.clickable(onClick = onDismiss) else Modifier),
        style = Muted.copy(color = Brand.Umbra),
    )
}

// ---- Signed out ---------------------------------------------------------------

@Composable
fun SignInScreen(busy: Boolean, error: String?, onSignIn: () -> Unit) {
    Page {
        Spacer(Modifier.weight(1f))
        EclipseMark(Modifier.size(88.dp))
        Spacer(Modifier.height(32.dp))
        Text("Everything off, everywhere, for a set time.", style = H1)
        Spacer(Modifier.height(12.dp))
        Text("One tap and every screen you own goes dark, then returns.", style = Lead)
        Spacer(Modifier.height(32.dp))
        PrimaryButton(if (busy) "Signing in…" else "Sign in with Google", onSignIn, enabled = !busy)
        ErrorText(error)
        Spacer(Modifier.weight(1.2f))
    }
}

// ---- Accessibility setup ------------------------------------------------------

@Composable
fun SetupScreen(onOpenAccessibility: () -> Unit, onOpenAppInfo: () -> Unit, showRestrictedHint: Boolean) {
    Page {
        Wordmark()
        Spacer(Modifier.weight(1f))
        Text("One switch to turn on.", style = H1)
        Spacer(Modifier.height(12.dp))
        Text(
            "Totality sees which app is open through Android's accessibility settings. " +
                "It reads app names only, never what's on screen.",
            style = Lead,
        )
        Spacer(Modifier.height(28.dp))
        Column(Modifier.widthIn(max = 420.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Step(1, "Open Accessibility, then Installed apps (or Downloaded apps).")
            Step(2, "Choose Totality and switch it on.")
            if (showRestrictedHint) {
                Step(3, "Greyed out? Open App info, tap ⋮ at the top right, choose Allow restricted settings, then try again.")
            }
        }
        Spacer(Modifier.height(28.dp))
        PrimaryButton("Open Accessibility", onOpenAccessibility)
        if (showRestrictedHint) {
            Spacer(Modifier.height(8.dp))
            TextLink("Open App info", onOpenAppInfo)
        }
        Spacer(Modifier.weight(1.2f))
    }
}

@Composable
private fun Step(n: Int, text: String) {
    Row(verticalAlignment = Alignment.Top) {
        Text("$n", Modifier.width(24.dp), style = TextStyle(fontFamily = Fonts.Mono, fontSize = 15.sp, color = Brand.Muted))
        Text(text, style = Label)
    }
}

// ---- Idle ---------------------------------------------------------------------

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun IdleScreen(
    email: String?,
    allowedCount: Int,
    siteCount: Int,
    error: String?,
    onStart: (Int) -> Unit,
    onEditAllowList: () -> Unit,
    onSignOut: () -> Unit,
    onDismissError: () -> Unit,
) {
    var chosen by rememberSaveable { mutableStateOf<Int?>(50) }
    val custom = rememberTextFieldState()
    // Typing a number picks it; clearing the field falls back to no choice.
    LaunchedEffect(custom) {
        snapshotFlow { custom.text.toString() }.drop(1).collect { chosen = it.toIntOrNull() }
    }

    Page {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Wordmark()
            Spacer(Modifier.weight(1f))
            TextLink("Sign out", onSignOut)
        }
        Spacer(Modifier.weight(1f))
        Text("How long?", style = H1)
        Spacer(Modifier.height(24.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Durations.presets.forEach { m ->
                Chip("$m min", selected = custom.text.isEmpty() && chosen == m) {
                    custom.clearText()
                    chosen = m
                }
            }
            CustomChip(custom)
        }
        Spacer(Modifier.height(28.dp))
        val valid = Durations.isValid(chosen)
        PrimaryButton(
            if (valid) "Start · ${chosen} min" else "1 to 480 min",
            onClick = { chosen?.let(onStart) },
            enabled = valid,
            big = true,
        )
        Spacer(Modifier.height(12.dp))
        Text(
            if (valid) "Back at ${SessionFormat.clock(Instant.now().plusSeconds(chosen!! * 60L))}." else " ",
            style = Muted,
        )
        ErrorText(error, onDismissError)
        Spacer(Modifier.weight(1.2f))

        Row(
            Modifier
                .fillMaxWidth()
                .clip(CircleShape)
                .border(1.dp, Brand.Umbra.copy(alpha = 0.15f), CircleShape)
                .clickable(role = Role.Button, onClick = onEditAllowList)
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Still on during a session", style = Label, modifier = Modifier.weight(1f))
            Text(
                buildString {
                    append(if (allowedCount == 0) "Phone" else "Phone + $allowedCount")
                    append(if (siteCount == 0) " · no web" else " · $siteCount site${if (siteCount > 1) "s" else ""}")
                },
                style = Label.copy(color = Brand.Muted),
            )
        }
        if (email != null) {
            Spacer(Modifier.height(12.dp))
            Text(email, style = Muted.copy(fontSize = 12.sp))
        }
    }
}

@Composable
private fun Chip(text: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .clip(CircleShape)
            .background(if (selected) Brand.Umbra else Color.Transparent)
            .border(1.dp, Brand.Umbra, CircleShape)
            .semantics { this.selected = selected }
            .clickable(role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 10.dp),
    ) {
        Text(text, style = Label.copy(color = if (selected) Brand.Corona else Brand.Umbra))
    }
}

private val MinutesInput = InputTransformation.maxLengthReject(3).then {
    if (!asCharSequence().all(Char::isDigit)) revertAllChanges()
}

@Composable
private fun CustomChip(state: TextFieldState) {
    val selected = state.text.isNotEmpty()
    val fg = if (selected) Brand.Corona else Brand.Umbra
    Row(
        Modifier
            .clip(CircleShape)
            .background(if (selected) Brand.Umbra else Color.Transparent)
            .border(1.dp, Brand.Umbra, CircleShape)
            .padding(horizontal = 18.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicTextField(
            state,
            Modifier.width(48.dp).semantics { contentDescription = "Custom minutes" },
            inputTransformation = MinutesInput,
            lineLimits = TextFieldLineLimits.SingleLine,
            textStyle = Label.copy(color = fg, textAlign = TextAlign.End),
            cursorBrush = SolidColor(fg),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            decorator = { inner ->
                Box(contentAlignment = Alignment.CenterEnd) {
                    if (!selected) Text("Other", style = Label.copy(color = Brand.Muted))
                    inner()
                }
            },
        )
        Text(" min", style = Label.copy(color = fg))
    }
}

// ---- Allow-list -----------------------------------------------------------------

private class AppEntry(val pkg: String, val label: String, val icon: Drawable?)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AllowListScreen(
    initialApps: Set<String>,
    initialDomains: List<String>,
    onSave: (apps: Set<String>, domains: List<String>) -> Unit,
    onCancel: () -> Unit,
) {
    val context = LocalContext.current
    var picked by remember { mutableStateOf(initialApps) }
    var domains by remember { mutableStateOf(initialDomains) }
    val siteInput = rememberTextFieldState()
    var siteError by remember { mutableStateOf<String?>(null) }
    // Browsers follow the sites list, not the app list.
    val apps by produceState<List<AppEntry>?>(null) {
        value = withContext(Dispatchers.IO) {
            val browsers = Browsers.installed(context)
            val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            context.packageManager.queryIntentActivities(launcher, 0)
                .map { it.activityInfo.packageName }
                .distinct()
                .filter { it != context.packageName && it !in browsers }
                .map { AppEntry(it, context.labelOf(it), context.iconOf(it)) }
                .sortedBy { it.label.lowercase() }
        }
    }

    fun addSite() {
        val d = Sites.normalizeDomain(siteInput.text.toString())
        if (d == null) {
            siteError = "That isn't a site. Try something like docs.google.com."
            return
        }
        siteError = null
        siteInput.clearText()
        domains = Sites.cleanDomains(domains + d)
    }

    Page {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            TextLink("Cancel", onCancel)
            Spacer(Modifier.weight(1f))
            TextLink("Save", { onSave(picked, domains) })
        }
        Spacer(Modifier.height(16.dp))
        Text("Still on during a session", style = H1.copy(fontSize = 24.sp, lineHeight = 28.sp))
        Spacer(Modifier.height(8.dp))
        Text("Calls and the keyboard always work. Pick the few apps and sites you need.", style = Muted)
        Spacer(Modifier.height(16.dp))
        LazyColumn(Modifier.fillMaxWidth().weight(1f)) {
            item(key = "sites") {
                Column(Modifier.fillMaxWidth().padding(bottom = 20.dp)) {
                    Text("Sites", style = Label.copy(fontFamily = Fonts.Heading, fontSize = 18.sp))
                    Text(
                        "Browsers only open these. Leave it empty for no web at all. " +
                            "Works in Chrome, Samsung Internet, Firefox, Edge, Brave and DuckDuckGo; other browsers stay off.",
                        Modifier.padding(top = 4.dp, bottom = 12.dp),
                        style = Muted.copy(textAlign = TextAlign.Start),
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        domains.forEach { d -> SiteChip(d) { domains = domains - d } }
                    }
                    Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        BasicTextField(
                            siteInput,
                            Modifier
                                .weight(1f)
                                .border(1.dp, Brand.Umbra, CircleShape)
                                .padding(horizontal = 16.dp, vertical = 12.dp)
                                .semantics { contentDescription = "Add a site" },
                            lineLimits = TextFieldLineLimits.SingleLine,
                            textStyle = Label,
                            cursorBrush = SolidColor(Brand.Umbra),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done),
                            onKeyboardAction = { addSite() },
                            decorator = { inner ->
                                Box {
                                    if (siteInput.text.isEmpty()) Text("docs.google.com", style = Label.copy(color = Brand.Muted))
                                    inner()
                                }
                            },
                        )
                        Spacer(Modifier.width(8.dp))
                        Chip("Add", selected = false, onClick = ::addSite)
                    }
                    siteError?.let { Text(it, Modifier.padding(top = 8.dp), style = Muted.copy(color = Brand.Umbra, textAlign = TextAlign.Start)) }
                }
            }
            item(key = "apps-title") {
                Text("Apps", Modifier.padding(bottom = 4.dp), style = Label.copy(fontFamily = Fonts.Heading, fontSize = 18.sp))
            }
            val list = apps
            if (list == null) {
                item(key = "loading") { Text("Loading apps…", style = Muted) }
            } else {
                items(list, key = { it.pkg }) { app ->
                    val on = app.pkg in picked
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable(role = Role.Checkbox) { picked = if (on) picked - app.pkg else picked + app.pkg }
                            .padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        app.icon?.let {
                            Image(remember(app.pkg) { it.toBitmap(96, 96).asImageBitmap() }, null, Modifier.size(36.dp))
                        }
                        Text(app.label, style = Label, modifier = Modifier.padding(start = 14.dp).weight(1f))
                        Checkbox(
                            on,
                            onCheckedChange = null,
                            colors = CheckboxDefaults.colors(checkedColor = Brand.Umbra, uncheckedColor = Brand.Muted, checkmarkColor = Brand.Corona),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SiteChip(domain: String, onRemove: () -> Unit) {
    Row(
        Modifier
            .clip(CircleShape)
            .border(1.dp, Brand.Umbra, CircleShape)
            .padding(start = 14.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(domain, style = Label)
        Text(
            "×",
            Modifier
                .clip(CircleShape)
                .clickable(role = Role.Button, onClick = onRemove)
                .semantics { contentDescription = "Remove $domain" }
                .padding(horizontal = 10.dp, vertical = 8.dp),
            style = Label.copy(color = Brand.Muted, fontSize = 18.sp),
        )
    }
}
