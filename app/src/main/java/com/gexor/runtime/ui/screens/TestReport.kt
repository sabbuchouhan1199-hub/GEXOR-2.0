package com.gexor.runtime.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import com.gexor.runtime.Diagnostics

@Composable
fun TestReport() {
    val context = LocalContext.current
    var status by remember { mutableStateOf("") }
    fun openIssue(body: String) {
        val link = Uri.parse("https://github.com/sabbuchouhan1199-hub/GEXOR-CGDS/issues/new")
            .buildUpon().appendQueryParameter("title", "P4 offline device report")
            .appendQueryParameter("body", body).build()
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, link))
        } catch (_: android.content.ActivityNotFoundException) {
            status = "Open GEXOR-CGDS on GitHub and create an issue with the saved report."
        }
    }
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        if (uri != null) {
            try {
                requireNotNull(context.contentResolver.openOutputStream(uri)).use { Diagnostics.export(it) }
                status = "Saved. Attach the text file to the GitHub issue and submit."
                openIssue("Attach the saved GEXOR-P4-report.txt here before submitting.")
            } catch (_: Exception) {
                status = "Could not save report. Choose a writable folder and try again."
            }
        }
    }
    Text("P4 offline test report", style = MaterialTheme.typography.titleLarge)
    Text("Includes app events since this test build was installed. Chat text and keys are excluded. Review and submit in the private GEXOR-CGDS repository.")
    Button(onClick = {
        try {
            val report = Diagnostics.shortReport()
            if (report == null) save.launch("GEXOR-P4-report.txt")
            else openIssue("GEXOR 1.0.0-alpha.5 · P4 offline\n\n" + report)
        } catch (_: Exception) { status = "Could not read report." }
    }) { Text("Share test report") }
    Text("For longer reports, save the file when prompted, then attach it to the issue.")
    if (status.isNotEmpty()) Text(status)
}
