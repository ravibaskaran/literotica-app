package com.litapp.account

/** Fixed routes only. Browser handoff never accepts arbitrary URL input or browser state. */
internal enum class BrowserDestination(
    val url: String,
    val title: String,
    val action: String,
) {
    Account(
        "https://www.literotica.com/my/",
        "Account",
        "Open control panel in browser",
    ),
}
