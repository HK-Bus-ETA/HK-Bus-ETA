/*
 * This file is part of HKBusETA.
 *
 * Copyright (C) 2026. LoohpJames <jamesloohp@gmail.com>
 * Copyright (C) 2026. Contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <https://www.gnu.org/licenses/>.
 */
package com.loohp.hkbuseta.common.objects

import com.loohp.hkbuseta.common.utils.IntOrStringAsStringSerializer
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonContentPolymorphicSerializer
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

enum class RouteFareOperator(val path: String) {
    KMB("kmb"),
    CTB("ctb"),
    JOINT("joint"),
    NLB("nlb"),
}

data class RouteFareKey(val operator: RouteFareOperator, val id: String) {

    init {
        require(isValidId(operator, id)) { "Invalid fare route ID" }
    }

    val url: String
        get() = "https://bussifares.hkbuseta.com/fares/${operator.path}/$id.json"

    companion object {
        private val routeNumberPattern = Regex("[A-Z0-9]+")
        private val nlbIdPattern = Regex("[0-9]+")

        private fun isValidId(operator: RouteFareOperator, id: String): Boolean =
            if (operator == RouteFareOperator.NLB) nlbIdPattern.matches(id) else routeNumberPattern.matches(id)

        fun from(route: Route, operator: Operator): RouteFareKey? {
            val fareOperator = when (operator) {
                Operator.KMB -> if (route.isKmbCtbJoint) RouteFareOperator.JOINT else RouteFareOperator.KMB
                Operator.CTB -> if (route.isKmbCtbJoint) RouteFareOperator.JOINT else RouteFareOperator.CTB
                Operator.NLB -> RouteFareOperator.NLB
                else -> return null
            }
            val id = if (fareOperator == RouteFareOperator.NLB) route.nlbId else route.routeNumber.uppercase()
            return if (isValidId(fareOperator, id)) RouteFareKey(fareOperator, id) else null
        }
    }
}

@Serializable
data class RouteFareDocument(
    val schemaVersion: Int,
    val retrievedAt: String,
    val route: RouteFareIdentity,
    val sectionFares: List<RouteSectionFare>,
    val interchanges: List<RouteFareInterchange>,
    val sources: List<RouteFareSource>,
    val refresh: RouteFareRefresh? = null,
) {
    fun twoWaySectionFaresFor(selectedRoute: Route): List<RouteSectionFare> {
        val routeNumber = Regex.escape(route.number)
        val heading = Regex(
            """^(?:Route\s+|路線\s*)?${routeNumber}\s*(?:往\s*|to\s+|towards\s+)(.+)$""",
            RegexOption.IGNORE_CASE,
        )
        val destinations = setOf(
            selectedRoute.dest["en"].fareDirectionKey(),
            selectedRoute.dest["zh"].fareDirectionKey(),
        )
        return sectionFares.filter { fare ->
            if (fare.kind != "twoWaySectionFare" || (fare.tapAgain == null && !fare.tellDriver)) return@filter false
            // KMB route notices publish their destination as the first line of the conditions.
            val title = fare.conditions?.lineSequence()?.firstOrNull()?.trim()
            val direction = title?.let { heading.matchEntire(it)?.groupValues?.get(1) }
            direction == null || direction.fareDirectionKey() in destinations
        }
    }
}

private fun String.fareDirectionKey(): String = lowercase().filter { it.isLetterOrDigit() }

@Serializable
data class RouteFareIdentity(
    val operator: String,
    val id: String,
    val number: String,
    val operators: List<String> = emptyList(),
)

@Serializable
data class RouteSectionFare(
    val language: String,
    val sourceUrl: String,
    val kind: String,
    val fareCents: Int? = null,
    val description: String? = null,
    val from: String? = null,
    val to: String? = null,
    val dayDescription: String? = null,
    val conditions: String? = null,
    @Serializable(with = IntOrStringAsStringSerializer::class)
    val sourceFareText: String? = null,
    val sourceOperator: String? = null,
    val tapAgain: RouteFareTapAgain? = null,
    val tellDriver: Boolean = false,
)

@Serializable
data class RouteFareTapAgain(
    val readers: List<String>,
    val sourceUrl: String,
    val locations: List<String> = emptyList(),
)

@Serializable
data class RouteFareLeg(
    val operator: String? = null,
    val routeNumber: String? = null,
    val direction: String? = null,
    val sourceDirectionCode: String? = null,
    val description: String? = null,
)

@Serializable
data class RouteFareDiscount(
    val kind: String? = null,
    val amountsCents: Map<String, Int> = emptyMap(),
    val sourceText: String? = null,
)

@Serializable
data class RouteFareSource(
    val sourceUrl: String,
    val language: String? = null,
    val sourceOperator: String? = null,
    val status: String? = null,
    val parsedFareRows: Int? = null,
)

@Serializable
data class RouteFareRefresh(
    val status: String,
    val attemptedAt: String,
    val unavailableSources: List<RouteFareSource>,
)

@Serializable(with = RouteFareInterchangeSerializer::class)
sealed interface RouteFareInterchange {

    val timeLimitMinutes: Int?

    @Serializable
    data class Offer(
        val language: String,
        val sourceUrl: String,
        val firstLeg: RouteFareLeg,
        val secondLeg: RouteFareLeg,
        val discount: RouteFareDiscount,
        override val timeLimitMinutes: Int? = null,
        val location: String? = null,
        val maxTransfers: Int? = null,
        val conditions: String? = null,
    ) : RouteFareInterchange

    @Serializable
    data class Group(
        val reports: List<RouteFareInterchangeReport>,
        val firstRouteNumber: String? = null,
        val secondRouteNumber: String? = null,
        override val timeLimitMinutes: Int? = null,
        val discountKind: String? = null,
        val adultAmountCents: Int? = null,
        val interchangeHub: String? = null,
    ) : RouteFareInterchange
}

private object RouteFareInterchangeSerializer :
    JsonContentPolymorphicSerializer<RouteFareInterchange>(RouteFareInterchange::class) {

    override fun selectDeserializer(element: JsonElement): KSerializer<out RouteFareInterchange> =
        if (element is JsonObject && "reports" in element) {
            RouteFareInterchange.Group.serializer()
        } else {
            RouteFareInterchange.Offer.serializer()
        }
}

@Serializable
data class RouteFareInterchangeReport(
    val sourceOperator: String,
    val discount: RouteFareDiscount,
    val localizations: Map<String, RouteFareInterchangeLocalization>,
    val maxTransfers: Int? = null,
) {

    fun localized(language: String): RouteFareInterchangeLocalization? =
        localizations[language] ?: localizations.values.firstOrNull()
}

@Serializable
data class RouteFareInterchangeLocalization(
    val sourceUrl: String,
    val firstLeg: RouteFareLeg,
    val secondLeg: RouteFareLeg,
    val location: String? = null,
    val conditions: String? = null,
)
