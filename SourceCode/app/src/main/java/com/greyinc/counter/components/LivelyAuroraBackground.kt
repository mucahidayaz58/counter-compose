package com.greyinc.counter.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color

/**
 * Tek renkli sade gece temalı arka plan.
 * Lacivert tonlarıyla derin ve huzurlu bir görünüm verir.
 */
@Composable
fun LivelyAuroraBackground(
    modifier: Modifier = Modifier,
    color: Color = Color(0xFF0B1020) // koyu gece laciverti
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(color)
    )
}
