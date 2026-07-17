package com.raja.babytracker.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.raja.babytracker.BabyViewModel
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun GrowthScreen(vm: BabyViewModel) {
    val weights by vm.weights.collectAsState()
    var input by remember { mutableStateOf("") }

    Column(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp)
    ) {
        Spacer(Modifier.height(16.dp))
        Text("Growth", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(16.dp))

        // Entry row
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it.filter { c -> c.isDigit() || c == '.' } },
                label = { Text("Weight in kg") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(12.dp))
            Button(
                onClick = {
                    input.toDoubleOrNull()?.let { kg ->
                        if (kg in 0.5..30.0) { vm.logWeight(kg); input = "" }
                    }
                },
                enabled = input.toDoubleOrNull() != null,
                modifier = Modifier.height(56.dp),
                shape = RoundedCornerShape(16.dp)
            ) { Text("Add") }
        }

        Spacer(Modifier.height(20.dp))

        if (weights.size >= 2) {
            Card(
                Modifier
                    .fillMaxWidth()
                    .height(220.dp),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                )
            ) {
                val lineColor = MaterialTheme.colorScheme.primary
                val dotColor = MaterialTheme.colorScheme.secondary
                Canvas(Modifier.fillMaxSize().padding(24.dp)) {
                    val values = weights.mapNotNull { it.value }
                    val minV = values.min() * 0.95
                    val maxV = values.max() * 1.05
                    val range = (maxV - minV).coerceAtLeast(0.1)
                    val stepX = if (values.size > 1) size.width / (values.size - 1) else 0f

                    val points = values.mapIndexed { i, v ->
                        Offset(
                            x = i * stepX,
                            y = size.height - ((v - minV) / range * size.height).toFloat()
                        )
                    }
                    val path = Path().apply {
                        moveTo(points.first().x, points.first().y)
                        points.drop(1).forEach { lineTo(it.x, it.y) }
                    }
                    drawPath(path, color = lineColor, style = Stroke(width = 6f))
                    points.forEach { drawCircle(color = dotColor, radius = 10f, center = it) }
                }
            }
            Spacer(Modifier.height(8.dp))
            val gained = (weights.last().value ?: 0.0) - (weights.first().value ?: 0.0)
            Text(
                "From ${weights.first().value} kg to ${weights.last().value} kg " +
                    "(${if (gained >= 0) "+" else ""}${"%.2f".format(gained)} kg)",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else if (weights.isEmpty()) {
            Text(
                "Add the birth weight to start the chart.",
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(Modifier.height(16.dp))

        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(weights.reversed(), key = { it.id }) { w ->
                Card(
                    Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                ) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("${w.value} kg", fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                        Text(
                            Instant.ofEpochMilli(w.timestamp).atZone(ZoneId.systemDefault())
                                .format(DateTimeFormatter.ofPattern("d MMM yyyy")),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}
