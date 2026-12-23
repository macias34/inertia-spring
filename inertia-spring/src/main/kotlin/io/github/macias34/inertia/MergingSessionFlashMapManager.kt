package io.github.macias34.inertia

import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.web.servlet.FlashMap
import org.springframework.web.servlet.support.SessionFlashMapManager
import java.util.concurrent.CopyOnWriteArrayList

public class MergingSessionFlashMapManager : SessionFlashMapManager() {
    override fun updateFlashMaps(
        flashMaps: List<FlashMap>,
        request: HttpServletRequest,
        response: HttpServletResponse,
    ) {
        super.updateFlashMaps(CopyOnWriteArrayList(flashMaps.mergedPerTarget()), request, response)
    }
}

private fun List<FlashMap>.mergedPerTarget(): List<FlashMap> = fold(emptyList()) { merged, flashMap ->
    val earlierMapForTheSameTarget = merged.firstOrNull { earlier -> earlier.stillWaitsForTheTargetOf(flashMap) }
        ?: return@fold merged + flashMap

    flashMap.takeInTheFlashOf(earlierMapForTheSameTarget)

    merged.filterNot { it === earlierMapForTheSameTarget } + flashMap
}

private fun FlashMap.stillWaitsForTheTargetOf(other: FlashMap): Boolean = hasTheTargetOf(other) && !isExpired

private fun FlashMap.hasTheTargetOf(other: FlashMap): Boolean =
    targetRequestPath == other.targetRequestPath && targetRequestParams == other.targetRequestParams

private fun FlashMap.takeInTheFlashOf(earlier: FlashMap) {
    val flashDataOfBoth = earlier.flashData().setAll(flashData())

    earlier.forEach { (key, value) -> putIfAbsent(key, value) }
    putFlashData(flashDataOfBoth)
}
