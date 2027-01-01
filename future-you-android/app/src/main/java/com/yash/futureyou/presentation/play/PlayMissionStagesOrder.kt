@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.yash.futureyou.presentation.play

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.yash.futureyou.data.play.OrderItem
import com.yash.futureyou.data.play.OrderRound
import com.yash.futureyou.data.play.PlayLevel
import com.yash.futureyou.presentation.components.CircularProgressRing
import com.yash.futureyou.presentation.components.FutureYouPrimaryButton
import com.yash.futureyou.presentation.components.StatusChip
import com.yash.futureyou.presentation.designsystem.AppShapes
import com.yash.futureyou.presentation.designsystem.AppSpacing
import com.yash.futureyou.presentation.designsystem.FutureYouThemeTokens
import kotlinx.coroutines.delay
import kotlin.math.ceil
import kotlin.math.roundToInt

private enum class OrderPhase { ORDER, PUNCHLINE, DELIVERY }

/* ------------------------------------------------------------------ */
/* 11, 16 & 18. PREP / Storytelling / Final Pitch (drag_order)        */
/* ------------------------------------------------------------------ */

@Composable
internal fun MissionDragOrderStage(
    level: PlayLevel,
    onStep: (Int, Int) -> Unit,
    onHint: (String) -> Unit,
    onFinish: MissionFinish,
    onAnswer: (Boolean) -> Unit = {}
) {
    val palette = FutureYouThemeTokens.colors
    val game = level.game
    val orderRounds = remember(level.id) {
        val fromRounds = game.orderRounds.filter { it.items.isNotEmpty() }
        when {
            fromRounds.isNotEmpty() -> fromRounds
            game.order.isNotEmpty() -> listOf(
                OrderRound(
                    prompt = level.prompt.takeIf { it.isNotBlank() } ?: "Put these in the right order",
                    items = game.order
                )
            )
            else -> emptyList()
        }
    }
    if (orderRounds.isEmpty()) {
        MissionSimpleCompleteStage(onFinish)
        return
    }

    val punchlineOptions = remember(level.id) { game.choices }
    val hasPunchline = punchlineOptions.isNotEmpty()
    val isFinalDelivery = remember(level.id) { level.id == "level-full-command" || level.level == 18 }
    val totalSteps = orderRounds.size + (if (hasPunchline) 1 else 0) + (if (isFinalDelivery) 1 else 0)

    var phase by remember(level.id) { mutableStateOf(OrderPhase.ORDER) }
    var roundIndex by remember(level.id) { mutableIntStateOf(0) }
    val safeRound = roundIndex.coerceIn(0, orderRounds.lastIndex)
    val currentRound = orderRounds[safeRound]
    val currentItems = currentRound.items

    val shuffled = remember(level.id, safeRound) { shuffledOrder(currentItems, level.level * 31 + safeRound) }
    val slots = remember(level.id, safeRound) {
        mutableStateListOf<String?>().also { list -> repeat(currentItems.size) { list.add(null) } }
    }
    var selectedId by remember(level.id, safeRound) { mutableStateOf<String?>(null) }
    var roundSolved by remember(level.id, safeRound) { mutableStateOf(false) }
    var checkFailed by remember(level.id, safeRound) { mutableStateOf(false) }
    var wrongChecks by remember(level.id) { mutableIntStateOf(0) }
    var finishedLocal by remember(level.id) { mutableStateOf(false) }

    var draggingId by remember(level.id, safeRound) { mutableStateOf<String?>(null) }
    var dragOffset by remember(level.id, safeRound) { mutableStateOf(Offset.Zero) }
    var dragStartCenter by remember(level.id, safeRound) { mutableStateOf(Offset.Zero) }
    var lastDragEndMs by remember(level.id, safeRound) { mutableStateOf(0L) }
    val slotBounds = remember(level.id, safeRound) { mutableMapOf<Int, Rect>() }
    val cardBounds = remember(level.id, safeRound) { mutableMapOf<String, Rect>() }

    var punchlineSolved by remember(level.id) { mutableStateOf(false) }
    var wrongPunchlineIndices by remember(level.id) { mutableStateOf(setOf<Int>()) }
    var wrongPunchlines by remember(level.id) { mutableIntStateOf(0) }

    var deliveryRunning by remember(level.id) { mutableStateOf(false) }
    var deliveryElapsed by remember(level.id) { mutableStateOf(0.0) }
    val deliveryTotal = 45.0

    val placedIds = slots.filterNotNull()
    val pool = shuffled.filter { item -> item.id !in placedIds }
    val allFilled = slots.all { it != null }

    val step = when (phase) {
        OrderPhase.ORDER -> safeRound + 1
        OrderPhase.PUNCHLINE -> orderRounds.size + 1
        OrderPhase.DELIVERY -> orderRounds.size + 1
    }
    ReportStep(step, totalSteps, onStep)

    val finalScore: () -> Int = {
        val floor = maxOf(80, level.unlockAfterScore)
        maxOf(floor, 100 - 6 * wrongChecks - 8 * wrongPunchlines)
    }

    val finish: () -> Unit = {
        if (!finishedLocal) {
            finishedLocal = true
            val result = LevelScoring.dragOrder(wrongChecks, wrongPunchlines)
            onFinish(result.score, result.metrics)
        }
    }

    LaunchedEffect(phase, safeRound) {
        when (phase) {
            OrderPhase.ORDER -> onHint(
                if (safeRound == 0) "Tap a card, then tap its numbered slot"
                else "Order the next answer, step by step"
            )
            OrderPhase.PUNCHLINE -> onHint("Pick the warm line that makes people smile")
            OrderPhase.DELIVERY -> onHint("Tap speak and deliver your intro calmly")
        }
    }

    LaunchedEffect(deliveryRunning) {
        if (!deliveryRunning) return@LaunchedEffect
        while (deliveryRunning && deliveryElapsed < deliveryTotal) {
            delay(100L)
            deliveryElapsed = (deliveryElapsed + 0.1).coerceAtMost(deliveryTotal)
        }
        if (deliveryRunning && deliveryElapsed >= deliveryTotal) {
            finish()
        }
    }

    val placeIntoSlot: (String, Int) -> Unit = { itemId, slotIndex ->
        if (!roundSolved && slotIndex in slots.indices) {
            val existingIndex = slots.indexOf(itemId)
            if (existingIndex >= 0) slots[existingIndex] = null
            slots[slotIndex] = itemId
            selectedId = null
            checkFailed = false
            draggingId = null
            dragOffset = Offset.Zero
            currentItems.firstOrNull { it.id == itemId }?.hint?.takeIf { it.isNotBlank() }?.let { onHint(it) }
        }
    }

    val clearSlot: (Int) -> Unit = { slotIndex ->
        if (!roundSolved && slotIndex in slots.indices && slots[slotIndex] != null) {
            slots[slotIndex] = null
            selectedId = null
            checkFailed = false
        }
    }

    val toggleSelect: (String) -> Unit = { itemId ->
        if (System.currentTimeMillis() - lastDragEndMs < 350L) {
            // Ignore the click that follows a long-press drag release.
        } else if (!roundSolved && pool.any { it.id == itemId }) {
            selectedId = if (selectedId == itemId) null else itemId
            if (selectedId == itemId) {
                currentItems.firstOrNull { it.id == itemId }?.hint?.takeIf { it.isNotBlank() }?.let { onHint(it) }
            }
        }
    }

    val checkOrder: () -> Unit = {
        if (!roundSolved && allFilled) {
            val expected = currentItems.map { it.id }
            if (slots.toList() == expected) {
                roundSolved = true
                checkFailed = false
                onAnswer(true)
                onHint(
                    when {
                        safeRound < orderRounds.lastIndex -> "Perfect order! Tap NEXT QUESTION ->"
                        hasPunchline || isFinalDelivery -> "Perfect order! Tap NEXT -> to continue"
                        else -> "Perfect order! Tap FINISH ->"
                    }
                )
            } else {
                wrongChecks += 1
                checkFailed = true
                onAnswer(false)
                val rightCount = slots.toList().zip(expected).count { (slotId, expectedId) -> slotId == expectedId }
                onHint("$rightCount of ${expected.size} right — check hints and retry")
            }
        }
    }

    val advanceFromOrder: () -> Unit = {
        if (roundSolved) {
            when {
                safeRound < orderRounds.lastIndex -> roundIndex = safeRound + 1
                hasPunchline -> phase = OrderPhase.PUNCHLINE
                isFinalDelivery -> phase = OrderPhase.DELIVERY
                else -> finish()
            }
        }
    }

    when (phase) {
        OrderPhase.ORDER -> {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                PillLabel(
                    text = if (orderRounds.size > 1) "QUESTION ${safeRound + 1} OF ${orderRounds.size}" else "PUT IN ORDER",
                    containerColor = palette.infoContainer,
                    contentColor = palette.onInfoContainer
                )
                StatusChip(
                    label = "${placedIds.size} of ${currentItems.size} placed",
                    containerColor = if (roundSolved) palette.successContainer else palette.brandPrimarySoft,
                    contentColor = if (roundSolved) palette.onSuccessContainer else palette.brandPrimary
                )
            }

            if (currentRound.prompt.isNotBlank()) {
                StageCard(modifier = Modifier.fillMaxWidth()) {
                    SectionLabel("YOUR TASK")
                    Text(
                        text = currentRound.prompt,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)
            ) {
                currentItems.indices.forEach { slotIndex ->
                    val placedId = slots[slotIndex]
                    val placedItem = currentItems.firstOrNull { it.id == placedId }
                    val expectedId = currentItems.getOrNull(slotIndex)?.id
                    val showMismatch = checkFailed && placedId != null && placedId != expectedId
                    val showMatch = checkFailed && placedId != null && placedId == expectedId
                    val slotColor = when {
                        placedItem == null -> MaterialTheme.colorScheme.surfaceContainerLow
                        showMatch -> palette.successContainer
                        showMismatch -> palette.warningContainer
                        else -> palette.selectedCardFill
                    }
                    val slotBorder = when {
                        placedItem == null && selectedId != null -> palette.brandPrimary
                        placedItem == null -> MaterialTheme.colorScheme.outlineVariant
                        showMatch -> palette.success
                        showMismatch -> palette.warning
                        else -> palette.selectedCardBorder
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(if (placedId != null) palette.brandPrimary else MaterialTheme.colorScheme.surfaceContainerHighest),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "${slotIndex + 1}",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = if (placedId != null) MaterialTheme.colorScheme.onPrimary else palette.mutedText
                            )
                        }
                        Surface(
                            onClick = {
                                val selected = selectedId
                                if (selected != null) {
                                    placeIntoSlot(selected, slotIndex)
                                } else {
                                    clearSlot(slotIndex)
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 56.dp)
                                .onGloballyPositioned { coordinates -> slotBounds[slotIndex] = coordinates.boundsInWindow() },
                            shape = AppShapes.OptionRow,
                            color = slotColor,
                            border = BorderStroke(
                                width = if (placedItem == null && selectedId != null) 1.5.dp else 1.dp,
                                color = slotBorder
                            )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = placedItem?.label ?: "Tap to place here",
                                    modifier = Modifier.weight(1f),
                                    style = if (placedItem != null) {
                                        MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                                    } else {
                                        MaterialTheme.typography.bodyMedium
                                    },
                                    color = if (placedItem != null) MaterialTheme.colorScheme.onSurface else palette.mutedText
                                )
                                if (placedItem != null && !roundSolved) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Remove from slot ${slotIndex + 1}",
                                        tint = palette.mutedText,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (!roundSolved) {
                SectionLabel("TAP A CARD, THEN ITS SLOT — OR HOLD AND DRAG")
                if (pool.isEmpty()) {
                    Text(
                        text = "All cards placed. Tap CHECK ANSWER.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.mutedText
                    )
                } else {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        pool.forEach { item ->
                            DraggableOrderCard(
                                item = item,
                                selected = selectedId == item.id,
                                dragging = draggingId == item.id,
                                dragOffset = dragOffset,
                                onClick = { toggleSelect(item.id) },
                                onBounds = { rect -> cardBounds[item.id] = rect },
                                onDragStart = {
                                    dragStartCenter = cardBounds[item.id]?.center ?: Offset.Zero
                                    draggingId = item.id
                                    dragOffset = Offset.Zero
                                    onHint("Drag it onto a numbered slot")
                                },
                                onDrag = { amount ->
                                    if (draggingId == item.id) {
                                        dragOffset += amount
                                    }
                                },
                                onDragEnd = {
                                    if (draggingId == item.id) {
                                        val dropPoint = dragStartCenter + dragOffset
                                        val targetSlot = slotBounds.entries
                                            .firstOrNull { (_, rect) -> rect.inflate(28f).contains(dropPoint) }
                                            ?.key
                                        if (targetSlot != null) {
                                            placeIntoSlot(item.id, targetSlot)
                                            onHint("Placed it! Tap CHECK ANSWER when ready")
                                        } else {
                                            onHint("Drop it on a numbered slot")
                                        }
                                    }
                                    draggingId = null
                                    dragOffset = Offset.Zero
                                    lastDragEndMs = System.currentTimeMillis()
                                },
                                onDragCancel = {
                                    draggingId = null
                                    dragOffset = Offset.Zero
                                    lastDragEndMs = System.currentTimeMillis()
                                }
                            )
                        }
                    }
                }
                selectedId?.let { selected ->
                    currentItems.firstOrNull { it.id == selected }?.let { item ->
                        TipCard(text = item.hint, badge = "CARD HINT")
                    }
                }
            } else {
                Surface(
                    shape = AppShapes.OptionRow,
                    color = palette.successContainer,
                    border = BorderStroke(1.dp, palette.success.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = palette.success,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Perfect order!",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.onSuccessContainer
                        )
                    }
                }
            }

            if (checkFailed && !roundSolved) {
                Surface(
                    shape = AppShapes.OptionRow,
                    color = palette.warningContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Not quite — tap a slot to swap cards and try again.",
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.onWarningContainer
                    )
                }
            }

            FutureYouPrimaryButton(
                text = when {
                    !allFilled -> "PLACE ALL ${currentItems.size} CARDS"
                    !roundSolved -> "CHECK ANSWER"
                    safeRound < orderRounds.lastIndex -> "NEXT QUESTION ->"
                    hasPunchline || isFinalDelivery -> "NEXT ->"
                    else -> "FINISH ->"
                },
                onClick = {
                    when {
                        !allFilled -> Unit
                        !roundSolved -> checkOrder()
                        else -> advanceFromOrder()
                    }
                },
                enabled = allFilled,
                modifier = Modifier.fillMaxWidth()
            )
        }

        OrderPhase.PUNCHLINE -> {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                PillLabel(
                    text = "WARM PUNCHLINE",
                    containerColor = palette.warningContainer,
                    contentColor = palette.onWarningContainer
                )
                StatusChip(
                    label = if (punchlineSolved) "Perfect!" else "Choose one",
                    containerColor = if (punchlineSolved) palette.successContainer else palette.brandPrimarySoft,
                    contentColor = if (punchlineSolved) palette.onSuccessContainer else palette.brandPrimary
                )
            }

            val storyItems = orderRounds.lastOrNull()?.items.orEmpty()
            StageCard(modifier = Modifier.fillMaxWidth()) {
                SectionLabel("YOUR STORY SO FAR")
                Text(
                    text = game.prompt?.takeIf { it.isNotBlank() } ?: "Pick the warm punchline",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurface
                )
                storyItems.forEach { item ->
                    Text(
                        text = "• ${item.label}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                punchlineOptions.forEachIndexed { optionIndex, choice ->
                    val isWrong = optionIndex in wrongPunchlineIndices
                    val tone = when {
                        punchlineSolved && choice.correct -> OptionTone.CORRECT
                        punchlineSolved -> OptionTone.MUTED
                        isWrong -> OptionTone.WRONG
                        else -> OptionTone.NEUTRAL
                    }
                    val clickable = !punchlineSolved && !isWrong
                    OptionCard(
                        text = choice.text,
                        tone = tone,
                        onClick = if (clickable) {
                            {
                                if (!punchlineSolved && optionIndex !in wrongPunchlineIndices) {
                                    if (choice.correct) {
                                        punchlineSolved = true
                                        onAnswer(true)
                                        onHint("Warm and friendly — that lands perfectly")
                                    } else {
                                        wrongPunchlineIndices = wrongPunchlineIndices + optionIndex
                                        wrongPunchlines += 1
                                        onAnswer(false)
                                        onHint("Not quite — pick the warm, kind line")
                                    }
                                }
                            }
                        } else {
                            null
                        },
                        trailing = if (punchlineSolved && choice.correct) {
                            {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = palette.success,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        } else {
                            null
                        }
                    )
                }
            }

            if (punchlineSolved) {
                Surface(
                    shape = AppShapes.OptionRow,
                    color = palette.successContainer,
                    border = BorderStroke(1.dp, palette.success.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        SectionLabel("WHY IT WORKS", color = palette.onSuccessContainer)
                        Text(
                            text = level.guide.confidence.ifBlank { "A simple story plus gentle humor makes your message memorable." },
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.onSuccessContainer
                        )
                    }
                }
            }

            FutureYouPrimaryButton(
                text = if (punchlineSolved) "FINISH ->" else "PICK THE WARM PUNCHLINE",
                onClick = finish,
                enabled = punchlineSolved,
                modifier = Modifier.fillMaxWidth()
            )
        }

        OrderPhase.DELIVERY -> {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                PillLabel(
                    text = "45-SECOND DELIVERY",
                    containerColor = palette.infoContainer,
                    contentColor = palette.onInfoContainer
                )
                StatusChip(
                    label = if (deliveryRunning) "Delivering…" else "Ready",
                    containerColor = if (deliveryRunning) palette.warningContainer else palette.brandPrimarySoft,
                    contentColor = if (deliveryRunning) palette.onWarningContainer else palette.brandPrimary
                )
            }

            val finalItems = orderRounds.lastOrNull()?.items.orEmpty()
            val assembledIntro = finalItems.joinToString(" ") { item ->
                val text = item.label.substringAfter(":", item.label).trim()
                text.ifBlank { item.label }
            }
            StageCard(modifier = Modifier.fillMaxWidth()) {
                SectionLabel("YOUR CONFIDENT INTRO")
                Text(
                    text = assembledIntro,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            val secondsLeft = ceil((deliveryTotal - deliveryElapsed).coerceAtLeast(0.0)).toInt().coerceIn(0, 45)
            val elapsedTenthsValue = (deliveryElapsed * 10.0).roundToInt().coerceAtLeast(0)
            Box(
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressRing(
                    progress = (deliveryElapsed / deliveryTotal).toFloat().coerceIn(0f, 1f),
                    size = 172.dp,
                    strokeWidth = 12.dp,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    progressColor = if (deliveryRunning && secondsLeft <= 5) palette.warning else palette.brandPrimary
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "${secondsLeft}s",
                            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "of 45 sec",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.mutedText
                        )
                    }
                }
            }
            Text(
                text = "Time: ${elapsedTenthsValue / 10}.${elapsedTenthsValue % 10}s / 45.0s",
                modifier = Modifier.fillMaxWidth(),
                style = MaterialTheme.typography.labelMedium,
                color = palette.mutedText,
                textAlign = TextAlign.Center
            )

            if (!deliveryRunning) {
                FutureYouPrimaryButton(
                    text = "TAP TO SPEAK",
                    onClick = {
                        deliveryElapsed = 0.0
                        deliveryRunning = true
                        onHint("Speak calmly — you've got this")
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                FutureYouPrimaryButton(
                    text = "I'M DONE",
                    onClick = finish,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun DraggableOrderCard(
    item: OrderItem,
    selected: Boolean,
    dragging: Boolean,
    dragOffset: Offset,
    onClick: () -> Unit,
    onBounds: (Rect) -> Unit,
    onDragStart: () -> Unit,
    onDrag: (Offset) -> Unit,
    onDragEnd: () -> Unit,
    onDragCancel: () -> Unit
) {
    val palette = FutureYouThemeTokens.colors
    Surface(
        onClick = onClick,
        modifier = Modifier
            .zIndex(if (dragging) 2f else 0f)
            .graphicsLayer {
                translationX = if (dragging) dragOffset.x else 0f
                translationY = if (dragging) dragOffset.y else 0f
                scaleX = if (dragging) 1.04f else 1f
                scaleY = if (dragging) 1.04f else 1f
                shadowElevation = if (dragging) 14f else 1f
            }
            .onGloballyPositioned { coordinates -> onBounds(coordinates.boundsInWindow()) }
            .pointerInput(item.id) {
                detectDragGesturesAfterLongPress(
                    onDragStart = { onDragStart() },
                    onDragEnd = { onDragEnd() },
                    onDragCancel = { onDragCancel() },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        onDrag(dragAmount)
                    }
                )
            }
            .widthIn(max = 340.dp),
        shape = AppShapes.OptionRow,
        color = if (selected) palette.selectedCardFill else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (selected || dragging) 1.5.dp else 1.dp,
            color = if (selected || dragging) palette.selectedCardBorder else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Text(
            text = item.label,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
