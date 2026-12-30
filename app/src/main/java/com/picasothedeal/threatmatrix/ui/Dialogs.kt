package com.picasothedeal.threatmatrix.ui

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.PersistableBundle
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.picasothedeal.threatmatrix.data.PASSWORD_MAX
import com.picasothedeal.threatmatrix.data.PASSWORD_MIN
import com.picasothedeal.threatmatrix.data.TOPIC_GROUPS
import com.picasothedeal.threatmatrix.data.TOPIC_MAX
import com.picasothedeal.threatmatrix.data.USERNAME_RE
import com.picasothedeal.threatmatrix.data.generatePassword
import com.picasothedeal.threatmatrix.data.normalizeTopic
import com.picasothedeal.threatmatrix.data.passwordStrength
import com.picasothedeal.threatmatrix.ui.theme.LocalPalette
import kotlinx.coroutines.launch
import java.util.Locale

// sensitive keeps the text out of the clipboard preview on newer phones
fun copyText(context: Context, text: String, sensitive: Boolean = false) {
    val clip = ClipData.newPlainText("Threat Matrix", text)
    if (sensitive && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        clip.description.extras = PersistableBundle().apply { putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true) }
    }
    context.getSystemService(ClipboardManager::class.java).setPrimaryClip(clip)
}

@Composable
private fun ModalPanel(title: String, onClose: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val palette = LocalPalette.current
    BackHandler(onBack = onClose)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.overlay)
            .clickable(remember { MutableInteractionSource() }, indication = null, onClickLabel = "Close", onClick = onClose)
            .safeDrawingPadding()
            .padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 460.dp)
                .fillMaxWidth()
                .background(palette.paper)
                .border(1.dp, palette.ink)
                // taps inside the panel must not close it
                .clickable(remember { MutableInteractionSource() }, indication = null) {}
                .padding(horizontal = 16.dp)
        ) {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Label(title, Modifier.weight(1f))
                BracketButton("Close", onClick = onClose)
            }
            Rule(strong = true)
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 20.dp),
                content = content
            )
        }
    }
}

@Composable
private fun ErrorBox(message: String) {
    val palette = LocalPalette.current
    Body(
        message,
        Modifier.fillMaxWidth().border(1.dp, palette.critical, SoftCorner).padding(horizontal = 12.dp, vertical = 10.dp),
        color = palette.critical,
        size = 14.sp
    )
    Spacer(Modifier.height(18.dp))
}

@Composable
private fun PasswordField(value: String, onValueChange: (String) -> Unit, shown: Boolean, onToggle: () -> Unit) {
    InputField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier.fillMaxWidth(),
        visualTransformation = if (shown) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false),
        trailing = { BracketButton(if (shown) "Hide" else "Show", onClick = onToggle) }
    )
}

@Composable
fun AuthDialog(viewModel: ThreatViewModel, dark: Boolean) {
    val palette = LocalPalette.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val turnstile = rememberTurnstileState()

    var isSignup by remember { mutableStateOf(false) }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var shown by remember { mutableStateOf(false) }
    var copied by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    val strength = passwordStrength(password)
    val canSubmit = !busy && username.isNotEmpty() && password.isNotEmpty() &&
        (!isSignup || (USERNAME_RE.matches(username) && strength.score > 0))

    fun switchMode(signup: Boolean) {
        if (isSignup == signup) return
        isSignup = signup
        error = null
        copied = false
    }

    ModalPanel(if (isSignup) "Create your account" else "Sign in", { viewModel.show(Modal.NONE) }) {
        Logo(Modifier.size(52.dp).align(Alignment.CenterHorizontally))
        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth().border(1.dp, palette.ink, SoftCorner).padding(2.dp), Arrangement.spacedBy(2.dp)) {
            for ((label, signup) in listOf("Sign in" to false, "Create account" to true)) {
                val active = isSignup == signup
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 44.dp)
                        .background(if (active) palette.ink else Color.Transparent, SoftCorner)
                        .clickable(enabled = !busy) { switchMode(signup) },
                    contentAlignment = Alignment.Center
                ) {
                    Label(label, color = if (active) palette.paper else palette.ink, size = 12.sp)
                }
            }
        }
        Spacer(Modifier.height(22.dp))

        error?.let { ErrorBox(it) }

        Label("Username", Modifier.padding(bottom = 7.dp))
        InputField(
            value = username,
            onValueChange = { text ->
                username = text.filter { it in 'a'..'z' || it in 'A'..'Z' || it in '0'..'9' || it in "_.-" }.take(32)
            },
            modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false)
        )
        if (isSignup) {
            Body(
                "3 to 32 characters. Letters, numbers, dot, dash and underscore.",
                Modifier.padding(top = 7.dp),
                color = palette.faint,
                size = 12.5.sp
            )
        }
        Spacer(Modifier.height(18.dp))

        Label("Password", Modifier.padding(bottom = 7.dp))
        PasswordField(
            value = password,
            onValueChange = {
                password = it.take(if (isSignup) PASSWORD_MAX else 4096)
                copied = false
            },
            shown = shown,
            onToggle = { shown = !shown }
        )

        if (isSignup) {
            Row(Modifier.fillMaxWidth().padding(top = 10.dp), Arrangement.spacedBy(3.dp)) {
                val fill = when (strength.score) {
                    1 -> palette.critical
                    2 -> palette.high
                    else -> palette.ink
                }
                repeat(4) { i ->
                    Box(Modifier.weight(1f).height(4.dp).background(if (i < strength.score) fill else palette.rule))
                }
            }
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                val hint = if (password.isEmpty()) "At least $PASSWORD_MIN characters. A long phrase works well." else strength.label
                Label(hint + if (copied) " · Copied. Save it in your password manager." else "", Modifier.weight(1f), color = palette.faint)
                LinkButton("Generate one") {
                    password = generatePassword()
                    shown = true
                    copyText(context, password, sensitive = true)
                    copied = true
                }
            }
        }

        Spacer(Modifier.height(18.dp))
        TurnstileWidget(turnstile, dark)
        Spacer(Modifier.height(18.dp))

        BoxButton(
            label = if (busy) "One moment…" else if (isSignup) "Create account" else "Sign in",
            modifier = Modifier.fillMaxWidth(),
            primary = true,
            enabled = canSubmit
        ) {
            busy = true
            error = null
            scope.launch {
                val token = turnstile.getToken()
                error = if (token == null) "Please complete the verification first."
                else viewModel.authenticate(isSignup, username, password, token).also { turnstile.reset() }
                busy = false
            }
        }
        Label(
            if (isSignup) "No email needed. That also means a lost password cannot be recovered."
            else "An account lets you follow topics, like items and leave comments.",
            Modifier.padding(top = 14.dp),
            color = palette.faint
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TopicGroup(title: String, content: @Composable () -> Unit) {
    SectionTitle(title)
    FlowRow(
        modifier = Modifier.padding(bottom = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) { content() }
}

@Composable
fun TopicsDialog(viewModel: ThreatViewModel) {
    val palette = LocalPalette.current
    val topics = viewModel.topics
    val full = topics.size >= TOPIC_MAX
    val known = remember { TOPIC_GROUPS.values.flatten().map { it.uppercase(Locale.ROOT) }.toSet() }
    var query by remember { mutableStateOf("") }
    val custom = normalizeTopic(query)

    fun toggle(label: String) {
        val topic = normalizeTopic(label) ?: return
        if (topic in topics) viewModel.changeTopics(topics - topic)
        else if (!full) viewModel.changeTopics(topics + topic)
    }

    ModalPanel("Topics you follow", { viewModel.show(Modal.NONE) }) {
        Body(
            "Pick the products and threats you care about. The “For you” view shows only items that mention them.",
            color = palette.dim
        )
        Spacer(Modifier.height(18.dp))
        InputField(
            value = query,
            onValueChange = { query = it.take(40) },
            modifier = Modifier.fillMaxWidth(),
            placeholder = "Search, or type your own"
        )
        if (custom != null && custom !in known && custom !in topics) {
            BoxButton("Add “$custom”", Modifier.padding(top = 8.dp), enabled = !full) {
                toggle(custom)
                query = ""
            }
        }
        Spacer(Modifier.height(20.dp))

        if (topics.isNotEmpty()) {
            TopicGroup("Following (${topics.size})") {
                topics.forEach { topic -> Option("$topic ×", selected = true) { toggle(topic) } }
            }
        }
        TOPIC_GROUPS.forEach { (group, list) ->
            val shown = list.filter { it.contains(query.trim(), ignoreCase = true) }
            if (shown.isNotEmpty()) {
                TopicGroup(group) {
                    shown.forEach { topic ->
                        val on = topic.uppercase(Locale.ROOT) in topics
                        Option(topic, selected = on, enabled = on || !full) { toggle(topic) }
                    }
                }
            }
        }

        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
            Label(
                if (full) "You can follow up to $TOPIC_MAX topics." else "Changes save automatically.",
                Modifier.weight(1f),
                color = palette.faint
            )
            BoxButton("Done", primary = true) { viewModel.show(Modal.NONE) }
        }
    }
}

@Composable
fun DeleteAccountDialog(viewModel: ThreatViewModel, username: String) {
    val palette = LocalPalette.current
    val scope = rememberCoroutineScope()
    var password by remember { mutableStateOf("") }
    var shown by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    ModalPanel("Delete account", { viewModel.show(Modal.NONE) }) {
        Body(
            "This permanently removes $username along with its topics, likes and comments. It cannot be undone.",
            color = palette.dim
        )
        Spacer(Modifier.height(18.dp))
        error?.let { ErrorBox(it) }
        Label("Confirm with your password", Modifier.padding(bottom = 7.dp))
        PasswordField(password, { password = it }, shown, { shown = !shown })
        Spacer(Modifier.height(22.dp))
        BoxButton(if (busy) "Deleting…" else "Delete account", Modifier.fillMaxWidth(), accent = palette.critical, enabled = password.isNotEmpty() && !busy) {
            busy = true
            error = null
            scope.launch {
                error = viewModel.deleteAccount(password)
                busy = false
            }
        }
        Spacer(Modifier.height(8.dp))
        BoxButton("Keep account", Modifier.fillMaxWidth()) { viewModel.show(Modal.NONE) }
    }
}
