package com.iydev.webins

import androidx.annotation.Keep
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import com.rk.activities.main.MainActivity
import com.rk.commands.ActionContext
import com.rk.commands.Command
import com.rk.commands.CommandProvider
import com.rk.commands.ToolbarConfiguration
import com.rk.extension.ExtensionAPI
import com.rk.extension.ExtensionContext
import com.rk.icons.Icon

private const val ID = "webins.open"

@Keep
@Suppress("unused")
class Main(context: ExtensionContext) : ExtensionAPI(context) {
    private val command =
        object : Command() {
            override val id: String = ID
            override fun getLabel(): String = "Webins"
            override fun getIcon(): Icon = Icon.VectorIcon(Icons.Default.Search)
            override fun execute(context: ActionContext) {
                val tabs = MainActivity.instance?.viewModel?.tabManager ?: return
                val used = tabs.tabs.map { it.name }.toSet()
                val n = generateSequence(1) { it + 1 }.first { "Web $it" !in used }
                tabs.addTab(BrowserTab("Web $n"), switchToTab = true, checkDuplicate = false)
            }
        }

    override fun onLoad() {
        CommandProvider.registerCommand(command)
        ToolbarConfiguration.removeEditorToolbarCommand(ID)
        ToolbarConfiguration.addEditorToolbarCommand(ID)
    }

    override fun onDispose() {
        ToolbarConfiguration.removeEditorToolbarCommand(ID)
        CommandProvider.unregisterCommand(command)
    }
}
