package com.bolirana.smart.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Marquee(text: String, modifier: Modifier = Modifier) {
    val sep = "        •        "
    Box(
        modifier.fillMaxWidth().height(38.dp).background(Color(0xAA000000)),
        contentAlignment = Alignment.CenterStart
    ) {
        Text(
            text = (text + sep).repeat(3),
            color = Color(0xFFFFC107),
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.basicMarquee(iterations = Int.MAX_VALUE, velocity = 70.dp)
        )
    }
}
