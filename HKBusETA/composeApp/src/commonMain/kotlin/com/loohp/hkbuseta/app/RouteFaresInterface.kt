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

package com.loohp.hkbuseta.app

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.loohp.hkbuseta.appcontext.common
import com.loohp.hkbuseta.common.appcontext.AppActiveContext
import com.loohp.hkbuseta.common.objects.BilingualText
import com.loohp.hkbuseta.common.objects.Operator
import com.loohp.hkbuseta.common.objects.Route
import com.loohp.hkbuseta.common.objects.RouteFareDiscount
import com.loohp.hkbuseta.common.objects.RouteFareDocument
import com.loohp.hkbuseta.common.objects.RouteFareInterchange
import com.loohp.hkbuseta.common.objects.RouteFareKey
import com.loohp.hkbuseta.common.objects.RouteFareLeg
import com.loohp.hkbuseta.common.objects.RouteFareOperator
import com.loohp.hkbuseta.common.objects.RouteNoticeExternal
import com.loohp.hkbuseta.common.objects.RouteSectionFare
import com.loohp.hkbuseta.common.objects.ctbRouteInfo
import com.loohp.hkbuseta.common.objects.ctbRouteInterchangePage
import com.loohp.hkbuseta.common.objects.kmbBbiPage
import com.loohp.hkbuseta.common.objects.kmbRouteInfo
import com.loohp.hkbuseta.common.objects.nlbRouteInfo
import com.loohp.hkbuseta.common.objects.withEn
import com.loohp.hkbuseta.common.shared.Registry
import com.loohp.hkbuseta.common.shared.RouteFareResult
import com.loohp.hkbuseta.common.shared.Shared
import com.loohp.hkbuseta.compose.ArrowDropDown
import com.loohp.hkbuseta.compose.PlatformButton
import com.loohp.hkbuseta.compose.PlatformCircularProgressIndicator
import com.loohp.hkbuseta.compose.PlatformIcon
import com.loohp.hkbuseta.compose.PlatformIcons
import com.loohp.hkbuseta.compose.PlatformOutlinedTextField
import com.loohp.hkbuseta.compose.PlatformTab
import com.loohp.hkbuseta.compose.PlatformTabRow
import com.loohp.hkbuseta.compose.PlatformText
import com.loohp.hkbuseta.compose.Search
import com.loohp.hkbuseta.shared.ComposeShared
import com.loohp.hkbuseta.utils.getColor
import kotlin.math.absoluteValue

internal val tapAgainSectionFareReminder = "雙向分段收費須再次拍卡" withEn "Tap again for two-way section fare"
internal val tellDriverSectionFareReminder = "上車時請先告知車長下車地點，再付款" withEn
    "Tell the driver your destination before paying"

@Composable
fun RouteFaresInterface(
    instance: AppActiveContext,
    route: Route,
    fareKey: RouteFareKey,
    result: RouteFareResult?,
    twoWaySectionFares: List<RouteSectionFare>,
    onRetry: () -> Unit,
) {
    val officialLinks = remember(route, fareKey.operator) { officialFareLinks(route, fareKey.operator) }
    key(fareKey) {
        when (result) {
            null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                PlatformCircularProgressIndicator()
            }
            RouteFareResult.Unavailable -> FareMessage(
                instance, "未能載入車費資料" withEn "Couldn’t load fare information", officialLinks
            ) {
                PlatformButton(onClick = onRetry) {
                    PlatformText(("重試" withEn "Retry")[Shared.language])
                }
            }
            RouteFareResult.NotFound, RouteFareResult.Unsupported -> FareMessage(
                instance, "未有此路線的車費資料" withEn "No fare information published for this route", officialLinks
            )
            is RouteFareResult.Available -> FareDocument(instance, route, result, twoWaySectionFares, officialLinks)
        }
    }
}

@Composable
private fun FareMessage(
    instance: AppActiveContext,
    message: BilingualText,
    links: List<RouteNoticeExternal>,
    action: (@Composable () -> Unit)? = null,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().navigationBarsPadding(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        item { PlatformText(message[Shared.language], textAlign = TextAlign.Center) }
        if (action != null) item { action() }
        items(links) { FareLink(instance, it.title[Shared.language], it.url[Shared.language]) }
    }
}

@Composable
private fun FareDocument(
    instance: AppActiveContext,
    route: Route,
    result: RouteFareResult.Available,
    twoWaySectionFares: List<RouteSectionFare>,
    officialLinks: List<RouteNoticeExternal>,
) {
    val document = result.document
    val language = Shared.language
    val sections = remember(twoWaySectionFares, document.route.operator, language) {
        localizedSections(twoWaySectionFares, document.route.operator, language)
    }
    val routeVariants = remember(instance, route.routeNumber) {
        Registry.getInstance(instance).findRoutes(route.routeNumber, true).mapNotNull { it.route }
    }
    val interchanges = remember(document, language, route, routeVariants) {
        val directionCodes = fareDirectionCodes(document.interchanges, route, routeVariants)
        localizedInterchanges(document.interchanges, language).mapNotNull {
            it.forDirection(route, routeVariants, directionCodes, language)
        }
    }
    var query by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue()) }
    val searchTerm = query.text.trim()
    val matchingInterchanges = remember(interchanges, searchTerm) {
        interchanges.filter { searchTerm.isEmpty() || it.matchesTargetRoute(searchTerm, route.routeNumber) }
    }
    var showInterchanges by rememberSaveable { mutableStateOf(sections.isEmpty() && interchanges.isNotEmpty()) }
    val tabState = rememberSaveableStateHolder()
    Column(Modifier.fillMaxSize().navigationBarsPadding()) {
        PlatformTabRow(selectedTabIndex = if (showInterchanges) 1 else 0) {
            PlatformTab(
                selected = !showInterchanges,
                onClick = { showInterchanges = false },
                text = { PlatformText(("雙向分段收費" withEn "Two-way section fare")[language]) }
            )
            PlatformTab(
                selected = showInterchanges,
                onClick = { showInterchanges = true },
                text = { PlatformText(("轉乘優惠" withEn "Interchange Discounts")[language], textAlign = TextAlign.Center) }
            )
        }
        if (showInterchanges && interchanges.isNotEmpty()) {
            PlatformOutlinedTextField(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                value = query,
                onValueChange = { query = it },
                placeholder = { PlatformText(("搜尋轉乘路線" withEn "Search target route")[language]) },
                leadingIcon = { PlatformIcon(PlatformIcons.Outlined.Search, contentDescription = null) },
                singleLine = true,
            )
        }
        tabState.SaveableStateProvider(if (showInterchanges) "interchanges" else "sections") {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (result.isCachedFallback || document.refresh?.status == "stale") {
                    item("stale") {
                        PlatformText(("現顯示上次取得的車費資料" withEn "Showing the last available fare information")[language])
                    }
                } else if (document.sources.any { it.status == "unavailable" }) {
                    item("partial") {
                        PlatformText(("部分車費資料暫未能提供" withEn "Some fare information is temporarily unavailable")[language])
                    }
                }
                if (showInterchanges) {
                    if (interchanges.isEmpty()) {
                        item("empty") { FareEmpty("未有已公布的轉乘優惠" withEn "No interchange discounts published") }
                    }
                    if (interchanges.isNotEmpty() && matchingInterchanges.isEmpty()) {
                        item("no-matches") { FareEmpty("沒有符合的轉乘路線" withEn "No matching target routes") }
                    }
                    items(matchingInterchanges) { interchange ->
                        InterchangeCard(instance, route, interchange, document, officialLinks)
                    }
                } else {
                    if (sections.isEmpty()) {
                        item("empty") {
                            FareEmpty("未有已公布的雙向分段收費" withEn "No two-way section fares published")
                        }
                    }
                    items(sections) { SectionFareCard(instance, route, it, document, officialLinks) }
                }
                item("operator-links") {
                    Column {
                        for (link in officialLinks) FareLink(instance, link.title[language], link.url[language])
                    }
                }
            }
        }
    }
}

@Composable
private fun FareEmpty(message: BilingualText) {
    PlatformText(message[Shared.language], modifier = Modifier.fillMaxWidth().padding(16.dp), textAlign = TextAlign.Center)
}

@Composable
private fun SectionFareCard(
    instance: AppActiveContext,
    route: Route,
    fare: RouteSectionFare,
    document: RouteFareDocument,
    links: List<RouteNoticeExternal>,
) {
    val endpoints = listOfNotNull(fare.from, fare.to).joinToString(" → ")
    val amount = fare.fareCents?.let(::fareAmount) ?: fare.sourceFareText
    val tapAgain = fare.tapAgain?.let {
        val onboard = "onboard" in it.readers
        val designatedStop = "designatedStop" in it.readers
        when {
            onboard && designatedStop -> "落車前可在車上確認，或落車後使用同一付款方式於指定位置重新確認" withEn
                "Validate on board before getting off, or use the same payment method at a designated location after getting off"
            onboard -> "落車前在車上再次拍卡或掃碼" withEn "Tap or scan again on board before getting off"
            designatedStop -> "落車後使用同一付款方式於指定位置重新確認" withEn
                "Validate again using the same payment method at a designated location after getting off"
            else -> "落車時以同一付款方式再次確認" withEn "Validate again using the same payment method when getting off"
        }
    }
    val language = Shared.language
    val readerLocations = fare.tapAgain?.locations.orEmpty().map(String::trim).filter { it.isNotEmpty() }.distinct()
    val description = fare.displayDescription()?.takeIf { it.isNotBlank() }
    val validatorBoundary = description?.takeIf { " > " in it }
    val hasDesignatedReader = fare.tapAgain?.readers?.contains("designatedStop") == true
    val sectionHeading = description ?: endpoints.ifBlank {
        ("雙向分段收費" withEn "Two-way section fare")[language]
    }
    val heading = if (hasDesignatedReader) {
        val firstStop = remember(instance, route, fare.sourceOperator) {
            val operator = fare.sourceOperator?.let(Operator::valueOf)
            val stops = operator?.let(route.stops::get) ?: route.stops.values.firstOrNull()
            Registry.getInstance(instance).getStopById(stops?.firstOrNull())?.name ?: route.orig
        }
        val origin = fare.from?.takeIf { it.isNotBlank() }
            ?: validatorBoundary?.substringBefore(" > ")
            ?: firstStop[language]
        if (readerLocations.isNotEmpty()) {
            ("${origin}至以下指定巴士站" withEn "From $origin to the designated stops below")[language]
        } else {
            ("由$origin" withEn "From $origin")[language]
        }
    } else {
        sectionHeading
    }
    FareCard(
        accentColors = fare.sourceOperator?.let { listOf(it) }.orEmpty().fareAccentColors(document),
        heading = heading,
        summary = listOfNotNull(
            fare.sourceOperator?.let(::fareOperatorName), amount, fare.dayDescription,
            tapAgain?.get(Shared.language),
            tellDriverSectionFareReminder[language].takeIf { fare.tellDriver },
        ),
    ) {
        if (hasDesignatedReader) {
            FareDetail(endpoints.ifBlank { validatorBoundary.orEmpty() })
        } else if (description != null) {
            FareDetail(endpoints)
        }
        if (readerLocations.isNotEmpty()) {
            PlatformText(("指定位置" withEn "Validator locations")[language], fontWeight = FontWeight.SemiBold)
            for (location in readerLocations) FareDetail(location)
        }
        FareDetail(fare.conditions)
        FareDetailLink(instance, fare.sourceUrl, links)
        fare.tapAgain?.sourceUrl?.takeIf { it != fare.sourceUrl }?.let {
            FareLink(instance, ("再次拍卡詳情" withEn "Tap-again instructions")[Shared.language], it)
        }
    }
}

@Composable
private fun InterchangeCard(
    instance: AppActiveContext,
    route: Route,
    interchange: RouteFareInterchange,
    document: RouteFareDocument,
    links: List<RouteNoticeExternal>,
) {
    val language = Shared.language
    val time = interchange.timeLimitMinutes?.let { ("$it 分鐘內" withEn "Within $it min")[language] }
    when (interchange) {
        is RouteFareInterchange.Offer -> {
            val first = fareLegPresentation(instance, route, interchange.firstLeg)
            val second = fareLegPresentation(instance, route, interchange.secondLeg)
            FareCard(
                accentColors = first.operators.fareAccentColors(document, interchange.firstLeg.routeNumber),
                heading = interchangeTitle(first, second),
                summary = listOfNotNull(discountSummary(interchange.discount), interchange.location, time),
            ) {
                FareDiscountDetails(interchange.discount, interchange.maxTransfers, interchange.conditions)
                FareDetailLink(instance, interchange.sourceUrl, links)
            }
        }
        is RouteFareInterchange.Group -> {
            val reports = interchange.reports.mapNotNull { report ->
                report.localized(language)?.let { report to it }
            }
            val hasMergedOperators = reports.map { (_, localized) ->
                localized.firstLeg.operator to localized.secondLeg.operator
            }.distinct().size > 1
            val titleReports = if (hasMergedOperators) {
                listOfNotNull(reports.firstOrNull { language in it.first.localizations } ?: reports.firstOrNull())
            } else {
                reports
            }
            val legs = titleReports.map { (_, localized) ->
                fareLegPresentation(instance, route, localized.firstLeg, hasMergedOperators) to
                    fareLegPresentation(instance, route, localized.secondLeg, hasMergedOperators)
            }
            val titles = legs.map { (first, second) -> interchangeTitle(first, second) }.distinct()
            val firstOperators = legs.flatMap { it.first.operators }.distinct()
                .ifEmpty { reports.map { it.first.sourceOperator }.distinct() }
            val location = if (interchange.interchangeHub == "crossHarbourTunnel") {
                ("海底隧道巴士轉乘站" withEn "Cross Harbour Tunnel bus interchange")[language]
            } else {
                reports.mapNotNull { it.second.location }.distinct().singleOrNull()
            }
            val discount = interchange.discountKind?.let { kind ->
                discountSummary(RouteFareDiscount(kind, interchange.adultAmountCents?.let { mapOf("adult" to it) }.orEmpty()))
            }
            FareCard(
                accentColors = firstOperators.fareAccentColors(document, interchange.firstRouteNumber),
                heading = titles.joinToString("\n").ifBlank {
                    listOfNotNull(interchange.firstRouteNumber ?: document.route.number, interchange.secondRouteNumber)
                        .joinToString(" → ")
                },
                summary = listOfNotNull(discount, location, time),
            ) {
                reports.forEachIndexed { index, (report, localized) ->
                    if (index > 0) HorizontalDivider(Modifier.padding(vertical = 4.dp))
                    if (localized.location != location) FareDetail(localized.location)
                    FareDetail(discountSummary(report.discount))
                    FareDiscountDetails(report.discount, report.maxTransfers, localized.conditions)
                    FareDetailLink(instance, localized.sourceUrl, links)
                }
            }
        }
    }
}

@Composable
private fun FareCard(
    accentColors: List<Color>,
    heading: String,
    summary: List<String>,
    details: @Composable () -> Unit,
) {
    var expanded by rememberSaveable(heading) { mutableStateOf(false) }
    val action = if (expanded) ("收起詳情" withEn "Hide details") else ("展開詳情" withEn "Show details")
    val accentColor = ComposeShared.rememberOperatorColor(
        accentColors.firstOrNull() ?: Color.Transparent, accentColors.getOrNull(1)
    )
    OutlinedCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
        Column(Modifier.fillMaxWidth().drawWithContent {
            drawContent()
            val thickness = 5.dp.toPx()
            drawLine(
                color = accentColor.value,
                start = Offset(thickness / 2F, 0F),
                end = Offset(thickness / 2F, size.height),
                strokeWidth = thickness,
            )
        }) {
            Row(
                modifier = Modifier.fillMaxWidth()
                    .clickable(role = Role.Button, onClickLabel = action[Shared.language]) { expanded = !expanded }
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1F), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    PlatformText(heading, fontWeight = FontWeight.SemiBold)
                    for (line in summary.distinct()) FareDetail(line)
                }
                PlatformIcon(
                    PlatformIcons.Filled.ArrowDropDown, contentDescription = null,
                    modifier = Modifier.size(22.dp).rotate(if (expanded) 180F else 0F),
                )
            }
            if (expanded) {
                HorizontalDivider()
                Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    details()
                }
            }
        }
    }
}

private fun List<String>.fareAccentColors(document: RouteFareDocument, routeNumber: String? = null): List<Color> =
    ifEmpty { document.route.operators.ifEmpty { listOf(document.route.operator) } }
        .map { Operator.valueOf(it).getColor(routeNumber ?: document.route.number, Color.Transparent) }
        .filter { it != Color.Transparent }.distinct()

@Composable
private fun FareDetail(text: String?) {
    if (!text.isNullOrBlank()) PlatformText(text, fontSize = 14.sp)
}

private data class FareLegPresentation(val label: String, val operators: List<String>) {
    fun title(includeOperators: Boolean = true): String =
        if (includeOperators && operators.isNotEmpty()) {
            operators.joinToString("/", transform = ::fareOperatorName) + " " + label
        } else {
            label
        }
}

private fun interchangeTitle(first: FareLegPresentation, second: FareLegPresentation): String =
    "${first.title()} → ${second.title(includeOperators = first.operators != second.operators)}"

@Composable
private fun fareLegPresentation(
    instance: AppActiveContext,
    route: Route,
    leg: RouteFareLeg,
    hasMergedOperators: Boolean = false,
): FareLegPresentation {
    val language = Shared.language
    val variants = remember(instance, route, leg) {
        val number = leg.routeNumber
        if (number == null) emptyList() else Registry.getInstance(instance).findRoutes(number, true)
            .mapNotNull { it.route }
            .let { if (number == route.routeNumber) it + route else it }
    }
    val publishedOperator = leg.operator?.let(Operator::valueOf)
    val destinations = leg.destinations()
    val destinationMatches = variants.filter {
        (publishedOperator == null || publishedOperator in it.bound) && it.dest.matchesFareDestination(destinations)
    }
    val hasJointRoute = destinationMatches.ifEmpty { variants }.any { it.isKmbCtbJoint }
    val operators = if (hasJointRoute && (leg.operator == null || hasMergedOperators)) {
        listOf("kmb", "ctb")
    } else {
        listOfNotNull(
            leg.operator ?: destinationMatches.flatMap { it.co }.distinct().singleOrNull()?.toString()
                ?: variants.flatMap { it.co }.distinct().singleOrNull()?.toString()
        )
    }
    val direction = destinationMatches.map { it.dest[language] }.distinct().singleOrNull() ?: leg.direction
    val name = leg.routeNumber ?: leg.description
    val label = listOfNotNull(name, direction?.takeUnless { it == name })
        .joinToString(" ").ifBlank { leg.label() }
    return FareLegPresentation(label, operators)
}

@Composable
private fun FareDiscountDetails(discount: RouteFareDiscount, maxTransfers: Int?, conditions: String?) {
    val language = Shared.language
    for ((category, cents) in discount.amountsCents) {
        val name = when (category) {
            "adult" -> ("成人" withEn "Adult")[language]
            "child" -> ("小童" withEn "Child")[language]
            "elderly", "senior" -> ("長者" withEn "Senior")[language]
            "student" -> ("學生" withEn "Student")[language]
            else -> category
        }
        FareDetail("$name · ${fareAmount(cents)}")
    }
    maxTransfers?.let { FareDetail(("最多轉乘 $it 次" withEn "Up to $it transfers")[language]) }
    FareDetail(conditions?.fareRemarkText())
    if (discount.kind == null && discount.amountsCents.isNotEmpty()) FareDetail(discount.sourceText)
}

private fun discountSummary(discount: RouteFareDiscount): String? {
    val language = Shared.language
    val label = when (discount.kind) {
        "reduction" -> ("減" withEn "Discount")[language]
        "combinedFare" -> ("兩程合計" withEn "Combined fare")[language]
        "rebateFirstLeg" -> ("回贈首程車費" withEn "First-leg rebate")[language]
        "freeSecondLeg" -> return ("第二程免費" withEn "Free second leg")[language]
        "secondLegFare" -> ("第二程車費" withEn "Second-leg fare")[language]
        else -> return discount.sourceText ?: discount.amountsCents["adult"]?.let(::fareAmount)
    }
    return listOfNotNull(label, discount.amountsCents["adult"]?.let(::fareAmount)).joinToString(" ")
}

private fun fareAmount(cents: Int): String {
    val magnitude = cents.toLong().absoluteValue
    val sign = if (cents < 0) "-" else ""
    val fraction = (magnitude % 100).toString().padStart(2, '0')
    return "$sign\$${magnitude / 100}.$fraction"
}

private fun RouteFareLeg.label(): String =
    description ?: routeNumber ?: direction ?: ("路線" withEn "Route")[Shared.language]

private fun fareOperatorName(operator: String): String = when (operator.lowercase()) {
    "kmb" -> ("九巴" withEn "KMB")[Shared.language]
    "ctb" -> ("城巴" withEn "Citybus")[Shared.language]
    "nlb" -> ("嶼巴" withEn "NLB")[Shared.language]
    else -> operator.uppercase()
}

private fun officialFareLinks(route: Route, operator: RouteFareOperator): List<RouteNoticeExternal> = buildList {
    if (operator == RouteFareOperator.KMB || operator == RouteFareOperator.JOINT) {
        add(kmbRouteInfo(route))
        add(kmbBbiPage)
    }
    if (operator == RouteFareOperator.CTB || operator == RouteFareOperator.JOINT) {
        add(ctbRouteInfo(route))
        add(ctbRouteInterchangePage(route))
    }
    if (operator == RouteFareOperator.NLB) add(nlbRouteInfo(route))
}

@Composable
private fun FareDetailLink(instance: AppActiveContext, source: String, officialLinks: List<RouteNoticeExternal>) {
    val language = Shared.language
    val destination = when {
        "/storage/BBI_route" in source -> officialLinks.firstOrNull { it === kmbBbiPage }?.url?.get(language)
        "/concessionApi/" in source -> officialLinks.firstOrNull { "/concession/" in it.url[language] }?.url?.get(language)
        "/app/newfare/" in source -> officialLinks.firstOrNull { "mobile.citybus.com.hk" in it.url[language] }?.url?.get(language)
        else -> null
    }
    FareLink(instance, ("查看營辦商資料" withEn "View operator source")[language], destination ?: source)
}

@Composable
private fun FareLink(instance: AppActiveContext, label: String, url: String) {
    if (url.startsWith("https://")) {
        val haptic = LocalHapticFeedback.current
        TextButton(onClick = instance.handleWebpages(url, false, haptic.common)) { PlatformText(label) }
    }
}

private data class SectionFareIdentity(
    val operator: String,
    val kind: String,
    val fareCents: Int?,
    val hasEndpoints: Boolean,
    val hasDayDescription: Boolean,
    val hasConditions: Boolean,
    val tapAgainReaders: List<String>?,
)

private fun localizedSections(
    fares: List<RouteSectionFare>,
    operator: String,
    language: String,
): List<RouteSectionFare> {
    fun RouteSectionFare.identity() = SectionFareIdentity(
        sourceOperator ?: operator, kind, fareCents, from != null && to != null,
        !dayDescription.isNullOrBlank(), !conditions.isNullOrBlank(), tapAgain?.readers,
    )
    val unique = fares.distinct()
    val languages = unique.groupBy { it.identity() }
        .mapValues { (_, variants) -> variants.groupingBy { it.language }.eachCount() }
    return unique.filter { row ->
        row.language == language || !languages.getValue(row.identity()).hasTranslation(row.language, language)
    }
}

private val citybusFareMarker = Regex("""\s*[#＃](?:\s*\d+)?\s*$""")
private val fareRemarkMarkup = Regex("""<(script|style)\b[^>]*>[\s\S]*?</\1\s*>|<[^>]+>""", RegexOption.IGNORE_CASE)
private val fareRemarkAnchor = Regex("""<a\b([^>]*)>([\s\S]*?)</a\s*>""", RegexOption.IGNORE_CASE)
private val fareTooltip = Regex("""\bdata-title\s*=\s*(['"])([\s\S]*?)\1""", RegexOption.IGNORE_CASE)
private val fareRemarkBreak = Regex("""<br\s*/?>|</p>""", RegexOption.IGNORE_CASE)
private val fareRemarkEntity = Regex("""&(amp|lt|gt|quot|apos|nbsp|#39);""", RegexOption.IGNORE_CASE)

private fun RouteSectionFare.displayDescription(): String? = description?.let {
    if (sourceOperator == "ctb" || "/app/newfare/" in sourceUrl) it.replace(citybusFareMarker, "") else it
}

private fun String.fareRemarkText(): String? = replace(fareRemarkAnchor) {
    fareTooltip.find(it.groupValues[1])?.groupValues?.get(2) ?: it.groupValues[2]
}.replace(fareRemarkBreak, "\n").replace(fareRemarkMarkup, "").replace(fareRemarkEntity) {
    when (it.groupValues[1].lowercase()) {
        "amp" -> "&"
        "lt" -> "<"
        "gt" -> ">"
        "quot" -> "\""
        "nbsp" -> " "
        else -> "'"
    }
}.trim().takeIf { it.isNotEmpty() }

private fun String.fareDestinationKey() = lowercase().filter { it.isLetterOrDigit() }
private fun RouteFareLeg.destinations() = direction.orEmpty().split(" / ")
    .map { it.fareDestinationKey() }.filter { it.isNotEmpty() }.toSet()

private fun BilingualText.matchesFareDestination(destinations: Set<String>) =
    this["zh"].fareDestinationKey() in destinations || this["en"].fareDestinationKey() in destinations

private fun RouteFareLeg.matchingBounds(operator: Operator, variants: List<Route>): Set<String> {
    val labels = destinations()
    return variants.filter { it.dest.matchesFareDestination(labels) }
        .mapNotNull { it.bound[operator] }.toSet()
}

private fun fareDirectionCodes(
    interchanges: List<RouteFareInterchange>,
    route: Route,
    variants: List<Route>,
): Map<Pair<Operator, String>, String> {
    val verified = mutableMapOf<Pair<Operator, String>, MutableSet<String>>()
    val allVariants = variants + route
    for (interchange in interchanges) {
        val legs = when (interchange) {
            is RouteFareInterchange.Offer -> listOf(interchange.firstLeg, interchange.secondLeg)
            is RouteFareInterchange.Group -> interchange.reports.flatMap { report ->
                report.localizations.values.flatMap { listOf(it.firstLeg, it.secondLeg) }
            }
        }
        for (leg in legs) {
            if (leg.routeNumber != route.routeNumber) continue
            val operator = leg.operator?.let(Operator::valueOf) ?: continue
            if (operator !in route.bound) continue
            val code = leg.sourceDirectionCode ?: continue
            val bounds = leg.matchingBounds(operator, allVariants)
            if (bounds.isNotEmpty()) verified.getOrPut(operator to code) { mutableSetOf() }.addAll(bounds)
        }
    }
    return buildMap {
        for ((key, bounds) in verified) {
            val bound = bounds.singleOrNull() ?: continue
            val oppositeBound = when (bound) {
                "O" -> "I"
                "I" -> "O"
                else -> continue
            }
            put(key, bound)
            val (operator, code) = key
            val oppositeCode = when (operator) {
                Operator.KMB -> when (code) {
                    "F1" -> "B1"
                    "B1" -> "F1"
                    else -> null
                }
                Operator.CTB -> when (code) {
                    "F" -> "B"
                    "B" -> "F"
                    else -> null
                }
                else -> null
            }
            if (oppositeCode != null && (operator to oppositeCode) !in verified &&
                allVariants.any { it.bound[operator] == oppositeBound }) {
                put(operator to oppositeCode, oppositeBound)
            }
        }
    }
}

private fun RouteFareInterchange.forDirection(
    route: Route,
    variants: List<Route>,
    directionCodes: Map<Pair<Operator, String>, String>,
    language: String,
): RouteFareInterchange? {
    fun includes(leg: RouteFareLeg): Boolean {
        if (leg.routeNumber != route.routeNumber) return true
        val operator = leg.operator?.let(Operator::valueOf) ?: return true
        val bound = route.bound[operator] ?: return true
        if (bound != "O" && bound != "I") return true
        val destinations = leg.destinations()
        if (route.dest.matchesFareDestination(destinations)) return true
        val matches = leg.matchingBounds(operator, variants)
        if (matches.any { bound in it }) return true
        if (matches.isNotEmpty() || route.orig.matchesFareDestination(destinations)) return false
        val publishedBound = leg.sourceDirectionCode?.let { directionCodes[operator to it] }
        return publishedBound == null || publishedBound == bound
    }

    return when (this) {
        is RouteFareInterchange.Offer -> takeIf { includes(firstLeg) && includes(secondLeg) }
        is RouteFareInterchange.Group -> {
            val matching = reports.filter {
                it.localized(language)?.let { includes(it.firstLeg) && includes(it.secondLeg) } ?: true
            }
            if (matching.isEmpty()) null else copy(reports = matching)
        }
    }
}

private fun RouteFareInterchange.matchesTargetRoute(query: String, current: String): Boolean {
    fun matches(routeNumber: String?) = routeNumber != current && routeNumber.equals(query, ignoreCase = true)
    return when (this) {
        is RouteFareInterchange.Offer -> matches(secondLeg.routeNumber)
        is RouteFareInterchange.Group -> matches(secondRouteNumber) || reports.any { report ->
            report.localizations.values.any { matches(it.secondLeg.routeNumber) }
        }
    }
}

private data class FareOfferIdentity(
    val source: String,
    val legs: List<Triple<String?, String?, String?>>,
    val timeLimit: Int?,
    val maxTransfers: Int?,
    val discount: RouteFareDiscount,
    val hasLocation: Boolean,
    val hasConditions: Boolean,
)

private fun localizedInterchanges(rows: List<RouteFareInterchange>, language: String): List<RouteFareInterchange> {
    if (rows.none { it is RouteFareInterchange.Offer }) return rows
    // Prefer the complete language version of each offer group. Keep unmatched reports.
    fun RouteFareInterchange.Offer.identity() = FareOfferIdentity(
        sourceUrl.replace("/route/en/", "/route/").replace("/route/tc/", "/route/"),
        listOf(firstLeg, secondLeg).map { Triple(it.operator, it.routeNumber, it.sourceDirectionCode) },
        timeLimitMinutes, maxTransfers, discount, !location.isNullOrBlank(), !conditions.isNullOrBlank(),
    )
    val unique = rows.distinct()
    val byIdentity = unique.filterIsInstance<RouteFareInterchange.Offer>()
        .filter { it.firstLeg.routeNumber != null && it.secondLeg.routeNumber != null }
        .groupBy { it.identity() }
        .mapValues { (_, variants) -> variants.groupingBy { it.language }.eachCount() }
    return unique.filter { row ->
        if (row !is RouteFareInterchange.Offer || row.language == language) return@filter true
        val matches = byIdentity[row.identity()] ?: return@filter true
        !matches.hasTranslation(row.language, language)
    }
}

private fun Map<String, Int>.hasTranslation(original: String, preferred: String): Boolean =
    this[preferred]?.let { it == this[original] } == true
