package app.trademonitoring.android

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.trademonitoring.core.navigation.DebugDemo

/** The list of debug demos that modules contribute (component gallery, chart spike, ...). */
@Composable
fun DebugMenuScreen(demos: List<DebugDemo>, onOpen: (DebugDemo) -> Unit) {
    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(16.dp)) {
        Text(stringResource(R.string.debug_menu_title), style = MaterialTheme.typography.headlineSmall)
        if (demos.isEmpty()) {
            Text(stringResource(R.string.debug_menu_empty), modifier = Modifier.padding(top = 16.dp))
        } else {
            LazyColumn {
                items(demos, key = { it.id }) { demo ->
                    Text(
                        text = stringResource(demo.titleRes),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.fillMaxWidth().clickable { onOpen(demo) }.padding(vertical = 12.dp),
                    )
                }
            }
        }
    }
}

@Composable
fun DebugDemoScreen(demo: DebugDemo?, onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        Button(onClick = onBack, modifier = Modifier.padding(8.dp)) { Text(stringResource(R.string.debug_demo_back)) }
        demo?.content?.invoke()
    }
}
