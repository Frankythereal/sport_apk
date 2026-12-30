package de.endurofit.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import de.endurofit.data.Calc
import de.endurofit.klaus.KlausSync
import de.endurofit.klaus.KlausWorker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Kopplung mit Klaus auf dem Mac im Heimnetz. */
@Composable
fun KlausSettings() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val an by KlausSync.gekoppelt.collectAsState()
    val zuletzt by KlausSync.zuletzt.collectAsState()
    val laeuft by KlausSync.laeuft.collectAsState()
    val meldung by KlausSync.meldung.collectAsState()
    var adresse by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var fehler by remember { mutableStateOf("") }
    var koppelt by remember { mutableStateOf(false) }
    var trennen by remember { mutableStateOf(false) }

    SectionCard("🎙️ Klaus", collapsible = true, startOpen = false, subtitle = if (an) "Gekoppelt" + (if (zuletzt > 0) " · ${Calc.fmtDateTime(zuletzt)}" else "") else "Nicht gekoppelt") {
        if (an) {
            Text(if (zuletzt > 0) "✅ Zuletzt geschickt: ${Calc.fmtDateTime(zuletzt)}" else "Gekoppelt, noch nichts geschickt", fontWeight = FontWeight.SemiBold)
            Hint("Neues geht im Heim-WLAN von selbst an Klaus: Tageswerte, Trainings, Essen und Ziele. Strecken, EKG, Krankheitstage und Präparate bleiben hier.", Modifier.padding(top = 4.dp))
            if (meldung.isNotBlank()) Text("⚠️ $meldung", Modifier.padding(top = 6.dp))
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(enabled = !laeuft, onClick = { scope.launch(Dispatchers.IO) { KlausSync.sync(ctx, sofort = true) } }) { Text(if (laeuft) "Schicke …" else "Jetzt schicken") }
                OutlinedButton(enabled = !laeuft, onClick = {
                    if (trennen) { KlausSync.trennen(); KlausWorker.planen(ctx); trennen = false } else trennen = true
                }) { Text(if (trennen) "Wirklich trennen" else "Trennen") }
            }
        } else {
            Hint("Öffne bei Klaus die Ansicht „Fitness“ und tippe auf „EnduroFit koppeln“. Dort stehen Adresse und Code. Das Handy muss im selben WLAN sein.")
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(adresse, { adresse = it }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Adresse") },
                placeholder = { Text("192.168.…") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri))
            OutlinedTextField(code, { code = it.uppercase() }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Code") },
                placeholder = { Text("ABCD-EFGH") }, keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters, autoCorrectEnabled = false))
            if (fehler.isNotBlank()) Text("⚠️ $fehler", Modifier.padding(top = 6.dp))
            Spacer(Modifier.height(8.dp))
            Button(enabled = !koppelt && adresse.isNotBlank() && code.isNotBlank(), onClick = {
                koppelt = true; fehler = ""
                scope.launch {
                    fehler = withContext(Dispatchers.IO) {
                        try { KlausSync.koppeln(adresse, code); KlausWorker.planen(ctx); KlausSync.sync(ctx, sofort = true); "" }
                        catch (e: KlausSync.Fehler) { e.message ?: "" }
                        catch (e: Exception) { "Das Koppeln hat nicht geklappt." }
                    }
                    if (fehler.isBlank()) { code = ""; adresse = "" }
                    koppelt = false
                }
            }) { Text(if (koppelt) "Verbinde …" else "Koppeln") }
        }
    }
}
