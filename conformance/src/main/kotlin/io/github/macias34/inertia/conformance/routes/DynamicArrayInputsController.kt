package io.github.macias34.inertia.conformance.routes

import io.github.macias34.inertia.precognition.Precognitive
import jakarta.validation.Valid
import org.springframework.http.ResponseEntity
import org.springframework.stereotype.Controller
import org.springframework.web.bind.annotation.ModelAttribute
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody

const val DYNAMIC_ARRAY_INPUTS_PATH = "/precognition/dynamic-array-inputs"

@Controller
@Precognitive
class DynamicArrayInputsController {
    @ModelAttribute
    fun waitBeforeTheInputIsRead() {
        Thread.sleep(VALIDATION_DELAY)
    }

    @PostMapping(DYNAMIC_ARRAY_INPUTS_PATH)
    @Suppress("UnusedParameter")
    fun validItems(@Valid @RequestBody items: ItemsForm): ResponseEntity<Void> = ResponseEntity.noContent().build()
}
