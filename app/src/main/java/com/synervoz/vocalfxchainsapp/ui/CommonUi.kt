package com.synervoz.vocalfxchainsapp.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.synervoz.vocalfxchainsapp.R

/** The Switchboard SDK wordmark shown at the top of every screen. */
@Composable
fun SwitchboardLogo(modifier: Modifier = Modifier) {
    Image(
        painter = painterResource(R.drawable.switchboard_sdk_logo_text),
        contentDescription = "Switchboard SDK",
        contentScale = ContentScale.Fit,
        modifier = modifier.height(40.dp),
    )
}

/** A single-select segmented control (filled = selected, outlined = not) replacing the v2 toggle group. */
@Composable
fun SegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(modifier = modifier.fillMaxWidth()) {
        options.forEachIndexed { index, label ->
            val segmentModifier = Modifier.weight(1f).padding(horizontal = 4.dp)
            if (index == selectedIndex) {
                Button(onClick = { onSelect(index) }, modifier = segmentModifier) { Text(label) }
            } else {
                OutlinedButton(onClick = { onSelect(index) }, modifier = segmentModifier) { Text(label) }
            }
        }
    }
}
