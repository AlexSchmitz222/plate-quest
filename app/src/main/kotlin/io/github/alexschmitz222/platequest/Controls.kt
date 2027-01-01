// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest

import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.ListItem
import androidx.compose.material3.Switch
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/**
 * The buttons of the app. Every button is a pill: the main action of a page is [Primary], everything else [Tonal], and
 * an action that destroys something is [Danger]. Plain text buttons exist only in dialogs and the update banner; a
 * button that only opens another page is a row with an arrow, not a button.
 */
enum class PillKind { Primary, Tonal, Danger }

// The default is the full width on purpose: a caller that wants another width passes its own modifier.
@Suppress("ModifierParameter")
@Composable
fun PillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier.fillMaxWidth(),
    kind: PillKind = PillKind.Tonal,
    @DrawableRes icon: Int? = null,
    enabled: Boolean = true,
) {
    val content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit = {
        if (icon != null) SymbolIcon(icon, null, size = SmallIcon)
        Text(text, Modifier.padding(start = if (icon != null) Spacing.small else 0.dp))
    }
    val height = modifier.heightIn(min = 48.dp)
    when (kind) {
        PillKind.Primary -> Button(onClick, height, enabled = enabled, shape = CircleShape, content = content)
        PillKind.Tonal -> FilledTonalButton(onClick, height, enabled = enabled, shape = CircleShape, content = content)
        PillKind.Danger -> FilledTonalButton(
            onClick, height, enabled = enabled, shape = CircleShape,
            colors = ButtonDefaults.filledTonalButtonColors(
                containerColor = MaterialTheme.colorScheme.errorContainer, contentColor = MaterialTheme.colorScheme.onErrorContainer,
            ),
            content = content,
        )
    }
}

/** One option of a [ChoiceGroup]: [key] is what the caller stores, [icon] is optional. */
data class Choice<T>(val key: T, val label: String, @DrawableRes val icon: Int? = null)

/**
 * A row of two or three connected buttons of which exactly one is selected (list or map, theme, language): the
 * Material 3 Expressive connected button group. The options share the width and wrap their text instead of cutting it.
 */
@Suppress("ModifierParameter")
@Composable
fun <T> ChoiceGroup(options: List<Choice<T>>, selected: T, onSelect: (T) -> Unit, modifier: Modifier = Modifier.fillMaxWidth()) {
    // With a large font the labels need the width more than the symbols do.
    val showIcons = LocalDensity.current.fontScale <= MAX_THUMB_FONT_SCALE
    val measurer = androidx.compose.ui.text.rememberTextMeasurer()
    val style = MaterialTheme.typography.labelLarge
    BoxWithConstraints(modifier) {
        // A label that does not fit its share of the row on one line would be split mid-word ("Deuts-ch"):
        // then the options stand one under the other, each over the whole width.
        val gap = ButtonGroupDefaults.ConnectedSpaceBetween
        val share = (maxWidth - gap * (options.size - 1)) / options.size
        val padding = ButtonDefaults.ContentPadding.calculateLeftPadding(LayoutDirection.Ltr) + ButtonDefaults.ContentPadding.calculateRightPadding(LayoutDirection.Ltr)
        val density = LocalDensity.current
        val fits = options.all { o ->
            val text = with(density) { measurer.measure(o.label, style).size.width.toDp() }
            val needed = text + padding
            (if (showIcons && o.icon != null) needed + SmallIcon + Spacing.small else needed) <= share
        }
        val button: @Composable (Int, Choice<T>, Modifier) -> Unit = { index, option, mod ->
            ToggleButton(
                checked = option.key == selected,
                onCheckedChange = { if (it) onSelect(option.key) },
                modifier = mod.heightIn(min = 48.dp).semantics { role = Role.RadioButton },
                shapes = when {
                    !fits -> androidx.compose.material3.ToggleButtonShapes(ToggleButtonDefaults.shape, ToggleButtonDefaults.pressedShape, ToggleButtonDefaults.checkedShape)
                    index == 0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                    index == options.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                },
            ) {
                val icon = option.icon.takeIf { showIcons }
                if (icon != null) SymbolIcon(icon, null, size = SmallIcon)
                Text(option.label, Modifier.padding(start = if (icon != null) Spacing.small else 0.dp))
            }
        }
        if (fits) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
            options.forEachIndexed { i, o -> button(i, o, Modifier.weight(1f)) }
        } else Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.tiny)) {
            options.forEachIndexed { i, o -> button(i, o, Modifier.fillMaxWidth()) }
        }
    }
}

/**
 * The one way to explain something longer than a line: an (i) button that opens a sheet with [title] and [text].
 * Under an element only a short line may stand; everything else goes behind this button.
 */
@Composable
fun InfoButton(title: String, text: String, modifier: Modifier = Modifier) {
    var open by rememberSaveable { mutableStateOf(false) }
    IconButton({ open = true }, modifier) { SymbolIcon(R.drawable.ic_information_outline, stringResource(R.string.more_about, title)) }
    if (open) InfoSheet(title, text) { open = false }
}

/** The same sheet behind a "More" chip where there is no room for a button, e.g. in the introduction. */
@Composable
fun InfoLink(title: String, text: String, modifier: Modifier = Modifier) = InfoChip(stringResource(R.string.more_info), title, text, modifier)

/** A fact as a chip ("+2 bonus") whose tap opens the explanation sheet; for a value that needs a word of explanation. */
@Composable
fun InfoChip(label: String, title: String, text: String, modifier: Modifier = Modifier) {
    var open by rememberSaveable { mutableStateOf(false) }
    androidx.compose.material3.AssistChip(
        { open = true }, { Text(label) }, modifier,
        trailingIcon = { SymbolIcon(R.drawable.ic_information_outline, null, size = SmallIcon) },
    )
    if (open) InfoSheet(title, text) { open = false }
}

/** [action] is a button under the text, for an explanation that ends in something to do. */
@Composable
internal fun InfoSheet(title: String, text: String, action: (@Composable () -> Unit)? = null, onDismiss: () -> Unit) {
    // Opens fully like the details; with a stop halfway "back" would only lower it after the phone was turned.
    ModalBottomSheet(onDismiss, sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = Spacing.medium).padding(bottom = Spacing.large),
            verticalArrangement = Arrangement.spacedBy(Spacing.medium),
        ) {
            Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
            Text(text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            action?.invoke()
            PillButton(stringResource(R.string.close), onDismiss)
        }
    }
}

/**
 * A fact with a symbol in front, at least 48 dp high; with [onClick] the row is a [FilledRow] (tappable things are filled),
 * [trailing] is e.g. an [InfoButton].
 */
@Composable
fun InfoRow(
    @DrawableRes icon: Int,
    text: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val row: @Composable (Modifier) -> Unit = { m ->
        Row(
            m.fillMaxWidth().heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.small),
        ) {
            SymbolIcon(icon, null, size = 20.dp, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(text, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
            trailing?.invoke()
        }
    }
    if (onClick == null) row(modifier) else FilledRow(Modifier.clickable(role = Role.Button, onClick = onClick)) { m -> row(m.then(modifier).padding(horizontal = Spacing.medium)) }
}

/**
 * A switch row: the title, at most one [short] line under it, and a longer explanation behind an [InfoButton] ([more]).
 * [compact] (the introduction, which explains things itself) shows the title only.
 */
@Composable
internal fun SettingToggle(
    @DrawableRes icon: Int?,
    @StringRes title: Int,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    @StringRes short: Int? = null,
    @StringRes more: Int? = null,
    enabled: Boolean = true,
    compact: Boolean = false,
) {
    val name = stringResource(title)
    val context = androidx.compose.ui.platform.LocalContext.current
    val action = Modifier.toggleable(checked, enabled = enabled, role = Role.Switch) {
        // The resource name, not the shown text: the report is English whatever the app language is.
        CrashLog.mark("switch ${context.resources.getResourceEntryName(title)} $it")
        onChange(it)
    }
    // In the introduction the toggle already sits inside a card; there it stays flat.
    val frame: @Composable (@Composable (Modifier) -> Unit) -> Unit = { body -> if (compact) body(action) else FilledRow(action, body) }
    val info: @Composable () -> Unit = { if (!compact && more != null) InfoButton(name, stringResource(more)) }
    // With a large font the title would be squeezed between symbol, (i) and switch and split mid-word ("Kar-te"):
    // then title and line get the whole width and (i) and switch sit under them.
    if (LocalDensity.current.fontScale > MAX_THUMB_FONT_SCALE) frame { m ->
        Column(m.fillMaxWidth().padding(Spacing.medium), verticalArrangement = Arrangement.spacedBy(Spacing.tiny)) {
            Text(name, style = MaterialTheme.typography.bodyLarge)
            if (!compact && short != null) Text(stringResource(short), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                info()
                Switch(checked, null, enabled = enabled)
            }
        }
    } else frame { m -> ListItem(
        modifier = m,
        headlineContent = { Text(name) },
        supportingContent = if (!compact && short != null) { { Text(stringResource(short)) } } else null,
        leadingContent = icon?.let { { SymbolIcon(it, null) } },
        trailingContent = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                info()
                Switch(checked, null, enabled = enabled)
            }
        },
        colors = rowColors(),
    ) }
}

/**
 * Round symbol button for tools in headers (back, settings, search, filter). A tonal fill makes it recognisable as a
 * button. One that switches something passes [active]: on, it has another shape and the primary fill, and TalkBack says so.
 * One that only shows that something is set behind it (the filter, which opens a menu) also passes [state], which
 * TalkBack says instead of "on" or "off".
 */
@Composable
fun ToolButton(
    icon: Int,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    active: Boolean? = null,
    state: String? = null,
    enabled: Boolean = true,
) {
    val button = when {
        state != null -> modifier.semantics { stateDescription = state }
        active != null -> modifier.semantics { toggleableState = ToggleableState(active) }
        else -> modifier
    }
    if (active == true) {
        androidx.compose.material3.FilledIconButton(onClick, button, enabled, MaterialTheme.shapes.medium) { SymbolIcon(icon, description) }
    } else {
        androidx.compose.material3.FilledTonalIconButton(onClick, button, enabled) { SymbolIcon(icon, description) }
    }
}
