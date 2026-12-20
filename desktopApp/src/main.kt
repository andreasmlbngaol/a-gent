package id.andreasmlbngaol.agent

import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import id.andreasmlbngaol.agent.resources.Res
import id.andreasmlbngaol.agent.resources.agent_app_icon
import org.jetbrains.compose.resources.painterResource

fun main() = application {
    val windowState = rememberWindowState(width = 1160.dp, height = 760.dp)
    Window(
        onCloseRequest = ::exitApplication,
        state = windowState,
        title = "AGent",
        icon = painterResource(Res.drawable.agent_app_icon),
    ) {
        App()
    }
}
