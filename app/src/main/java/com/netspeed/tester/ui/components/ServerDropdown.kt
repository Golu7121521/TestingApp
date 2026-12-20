package com.netspeed.tester.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.netspeed.tester.network.Servers

/** Drop-down button listing "Automatic (fastest)" plus every test server. */
@Composable
fun ServerDropdown(selectedId: String, onSelect: (String) -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    var open by remember { mutableStateOf(false) }
    val cs = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(14.dp)
    Box(modifier.alpha(if (enabled) 1f else 0.5f)) {
        Row(
            Modifier.fillMaxWidth().clip(shape).background(cs.surface.copy(alpha = 0.8f))
                .border(1.dp, cs.outline.copy(alpha = 0.3f), shape)
                .clickable(enabled = enabled) { open = true }
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Rounded.Dns, null, tint = cs.primary, modifier = Modifier.size(18.dp))
            Text(
                Servers.labelFor(selectedId), Modifier.weight(1f).padding(horizontal = 10.dp),
                maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold,
                style = MaterialTheme.typography.bodyMedium
            )
            Icon(Icons.Rounded.KeyboardArrowDown, "Choose server", tint = cs.onSurfaceVariant)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }, modifier = Modifier.heightIn(max = 420.dp)) {
            val ids = listOf(Servers.AUTO) + Servers.all.map { it.id }
            ids.forEach { id ->
                DropdownMenuItem(
                    text = { Text(Servers.labelFor(id), fontWeight = if (id == selectedId) FontWeight.Bold else FontWeight.Normal) },
                    trailingIcon = if (id == selectedId) {
                        { Icon(Icons.Rounded.Check, null, tint = cs.primary) }
                    } else null,
                    onClick = { open = false; onSelect(id) }
                )
            }
        }
    }
}
