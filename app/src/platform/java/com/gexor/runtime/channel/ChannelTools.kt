package com.gexor.runtime.channel

import androidx.compose.runtime.Composable
import androidx.lifecycle.ViewModel

const val channelDevelopment = false

// Platform builds contain no custom network updater or installer.
class ChannelTools : ViewModel() {
    fun checkAutomatically() = Unit
}

@Suppress("UNUSED_PARAMETER")
@Composable
fun ChannelInstaller(tools: ChannelTools) = Unit

@Suppress("UNUSED_PARAMETER")
@Composable
fun ChannelUpdateBanner(tools: ChannelTools) = Unit

@Suppress("UNUSED_PARAMETER")
@Composable
fun ChannelUpdateSettings(tools: ChannelTools) = Unit

@Composable
fun ChannelReportSettings() = Unit
