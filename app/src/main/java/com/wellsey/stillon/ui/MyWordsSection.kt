package com.wellsey.stillon.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wellsey.stillon.data.MyWordStore
import com.wellsey.stillon.detect.MyWord
import com.wellsey.stillon.ui.theme.LocalColors

/** Settings → My words: your group's own names for places and things. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ColumnScope.MyWordsSection() {
    val t = LocalColors.current
    val words by MyWordStore.words.collectAsState()
    // null = closed; a pair of (word being edited, or null for a new one)
    var editing by remember { mutableStateOf<Pair<MyWord?, Boolean>?>(null) }

    Text(
        "Teach me your group's lingo, like “spoons” for Wetherspoons or “the usual” for drinks.",
        color = t.dim,
        style = TextStyle(fontSize = 14.sp),
    )
    words.forEach { w ->
        Row(
            Modifier
                .fillMaxWidth()
                .glass()
                .clickable { editing = w to true }
                .padding(start = 14.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("“${w.phrase}”", color = t.text, style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Tag(w.kind.label, kindColor(w.kind))
                    describe(w)?.let { Text(it, color = t.dim, style = TextStyle(fontSize = 13.sp)) }
                }
            }
            IconButton(onClick = { MyWordStore.remove(w) }) {
                Icon(Icons.Rounded.Close, "Remove ${w.phrase}", tint = t.faint, modifier = Modifier.size(18.dp))
            }
        }
    }
    FlowRow { Pill("Add a word", Icons.Rounded.Add, primary = true) { editing = null to true } }

    editing?.let { (word, _) ->
        MyWordDialog(
            word = word,
            onDismiss = { editing = null },
            onSave = { MyWordStore.save(it, replacing = word); editing = null },
        )
    }
}

private fun describe(w: MyWord): String? = when (w.kind) {
    MyWord.Kind.Place -> "→ ${w.meaning}" + (w.alsoActivity.takeIf { it.isNotBlank() }?.let { " · counts as $it" } ?: "")
    MyWord.Kind.Activity -> "→ ${w.meaning}"
    MyWord.Kind.PlanWord -> "means someone's making plans"
    MyWord.Kind.Never -> "ignore messages with this"
}

@Composable
private fun kindColor(kind: MyWord.Kind) = LocalColors.current.let {
    when (kind) {
        MyWord.Kind.Place -> it.accent
        MyWord.Kind.Activity -> it.warn
        MyWord.Kind.PlanWord -> it.good
        MyWord.Kind.Never -> it.bad
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MyWordDialog(word: MyWord?, onDismiss: () -> Unit, onSave: (MyWord) -> Unit) {
    val t = LocalColors.current
    var phrase by remember { mutableStateOf(word?.phrase.orEmpty()) }
    var kind by remember { mutableStateOf(word?.kind ?: MyWord.Kind.Place) }
    var meaning by remember { mutableStateOf(word?.meaning.orEmpty()) }
    var also by remember { mutableStateOf(word?.alsoActivity.orEmpty()) }
    val draft = MyWord(phrase, kind, meaning, if (kind == MyWord.Kind.Place) also else "")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (word == null) "Add a word" else "Edit word") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = phrase, onValueChange = { phrase = it },
                    label = { Text("Word or phrase") }, placeholder = { Text("spoons") },
                    singleLine = true, modifier = Modifier.fillMaxWidth(),
                )
                Text("It's a…", color = t.dim, style = TextStyle(fontSize = 13.sp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    MyWord.Kind.entries.forEach { k -> Pill(k.label, primary = kind == k) { kind = k } }
                }
                Text("e.g. ${kind.hint}", color = t.faint, style = TextStyle(fontSize = 12.sp))
                when (kind) {
                    MyWord.Kind.Place -> {
                        OutlinedTextField(
                            value = meaning, onValueChange = { meaning = it },
                            label = { Text("Which means") }, placeholder = { Text("Wetherspoons") },
                            singleLine = true, modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = also, onValueChange = { also = it },
                            label = { Text("Usually for (optional)") }, placeholder = { Text("Drinks") },
                            singleLine = true, modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    MyWord.Kind.Activity -> OutlinedTextField(
                        value = meaning, onValueChange = { meaning = it },
                        label = { Text("Which means") }, placeholder = { Text("Drinks") },
                        singleLine = true, modifier = Modifier.fillMaxWidth(),
                    )
                    else -> {}
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(draft) }, enabled = draft.isValid) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
