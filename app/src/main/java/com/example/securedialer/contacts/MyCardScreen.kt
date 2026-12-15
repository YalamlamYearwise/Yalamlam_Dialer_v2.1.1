package com.example.securedialer.contacts

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.securedialer.settings.MyCardData
import com.example.securedialer.ui.common.Avatar
import com.example.securedialer.ui.common.tryStartActivity
import com.example.securedialer.ui.theme.GlassBackground
import com.example.securedialer.ui.theme.glassSurface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun MyCardScreen(
    card: MyCardData,
    onSaveCard: (MyCardData) -> Unit,
    onBack: () -> Unit,
    onMessage: (String) -> Unit,
) {
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    var editing by remember { mutableStateOf(false) }

    val resolvedPhones = remember(card) {
        card.phones.ifEmpty {
            listOfNotNull(
                card.phonePrimary.takeIf { it.isNotBlank() }?.let { ContactPhone(it, ContactNumber.dialable(it), "Mobile") },
                card.phoneSecondary.takeIf { it.isNotBlank() }?.let { ContactPhone(it, ContactNumber.dialable(it), "Work") },
            )
        }
    }
    val resolvedEmails = remember(card) {
        card.emails.ifEmpty {
            listOfNotNull(
                card.emailPrimary.takeIf { it.isNotBlank() }?.let { ContactEmail(it, "Home") },
                card.emailSecondary.takeIf { it.isNotBlank() }?.let { ContactEmail(it, "Work") },
            )
        }
    }
    val resolvedAddresses = remember(card) {
        card.addresses.ifEmpty {
            listOfNotNull(card.address.takeIf { it.isNotBlank() }?.let { ContactLabeledValue(it, "Home") })
        }
    }
    val resolvedWebsites = remember(card) {
        card.websites.ifEmpty { listOfNotNull(card.website.takeIf { it.isNotBlank() }) }
    }

    val vCard = remember(card, resolvedPhones, resolvedEmails, resolvedAddresses, resolvedWebsites) {
        QrCode.vCard4(
            fn = card.name,
            family = card.lastName,
            given = card.firstName,
            middle = card.middleName,
            prefix = card.prefix,
            suffix = card.suffix,
            phones = resolvedPhones.map { it.label to it.raw },
            emails = resolvedEmails.map { it.label to it.address },
            org = card.organization,
            title = card.title,
            address = resolvedAddresses.firstOrNull()?.value.orEmpty(),
            url = resolvedWebsites.firstOrNull().orEmpty(),
            note = card.note,
            birthday = card.dates.firstOrNull()?.value.orEmpty(),
        )
    }

    val qrBitmap by produceState<ImageBitmap?>(null, vCard) {
        value = withContext(Dispatchers.Default) { QrCode.render(vCard, 640)?.asImageBitmap() }
    }

    if (editing) {
        val draft = remember(card, resolvedPhones, resolvedEmails, resolvedAddresses, resolvedWebsites) {
            ContactDetailsDraft(
                displayName = if (card.name == "My card") "" else card.name,
                prefix = card.prefix,
                firstName = card.firstName,
                middleName = card.middleName,
                lastName = card.lastName,
                suffix = card.suffix,
                phoneticName = card.phoneticFirst,
                phoneticMiddle = card.phoneticMiddle,
                phoneticLast = card.phoneticLast,
                organization = card.organization,
                title = card.title,
                phones = resolvedPhones.ifEmpty { listOf(ContactPhone("", null, "Mobile")) },
                emails = resolvedEmails,
                im = card.im,
                imLabel = card.imLabel,
                address = resolvedAddresses.firstOrNull()?.value.orEmpty(),
                addressLabel = resolvedAddresses.firstOrNull()?.label ?: "Home",
                addresses = resolvedAddresses,
                website = resolvedWebsites.firstOrNull().orEmpty(),
                websites = resolvedWebsites,
                internetCall = card.internetCalls.firstOrNull().orEmpty(),
                internetCalls = card.internetCalls,
                birthday = card.dates.firstOrNull()?.value.orEmpty(),
                dateLabel = card.dates.firstOrNull()?.label ?: "Birthday",
                dates = card.dates,
                relationship = card.relationships.firstOrNull()?.value.orEmpty(),
                relationshipLabel = card.relationships.firstOrNull()?.label ?: "Assistant",
                relationships = card.relationships,
                nickname = card.nickname,
                note = card.note,
            )
        }
        ContactEditorScreen(
            initialDraft = draft,
            accounts = emptyList(),
            groups = emptyList(),
            isMyCard = true,
            onSave = { updated ->
                val fullName = updated.displayName.ifBlank {
                    listOf(updated.prefix, updated.firstName, updated.middleName, updated.lastName, updated.suffix)
                        .filter { it.isNotBlank() }.joinToString(" ")
                }.ifBlank { "My card" }
                onSaveCard(
                    MyCardData(
                        name = fullName,
                        phonePrimary = updated.phones.getOrNull(0)?.raw.orEmpty(),
                        phoneSecondary = updated.phones.getOrNull(1)?.raw.orEmpty(),
                        emailPrimary = updated.emails.getOrNull(0)?.address.orEmpty(),
                        emailSecondary = updated.emails.getOrNull(1)?.address.orEmpty(),
                        organization = updated.organization,
                        address = updated.addresses.firstOrNull()?.value.orEmpty(),
                        website = updated.websites.firstOrNull().orEmpty(),
                        note = updated.note,
                        prefix = updated.prefix,
                        firstName = updated.firstName,
                        middleName = updated.middleName,
                        lastName = updated.lastName,
                        suffix = updated.suffix,
                        phoneticFirst = updated.phoneticName,
                        phoneticMiddle = updated.phoneticMiddle,
                        phoneticLast = updated.phoneticLast,
                        title = updated.title,
                        phones = updated.phones,
                        emails = updated.emails,
                        im = updated.im,
                        imLabel = updated.imLabel,
                        addresses = updated.addresses,
                        nickname = updated.nickname,
                        websites = updated.websites,
                        internetCalls = updated.internetCalls,
                        dates = updated.dates,
                        relationships = updated.relationships,
                    )
                )
                editing = false
            },
            onCancel = { editing = false },
        )
        return
    }

    BackHandler { onBack() }

    val detailRows = remember(card, resolvedPhones, resolvedEmails, resolvedAddresses, resolvedWebsites) {
        buildList {
            resolvedPhones.forEach { add(it.raw to it.label) }
            resolvedEmails.forEach { add(it.address to it.label) }
            if (card.organization.isNotBlank()) add(card.organization to "Organization")
            if (card.title.isNotBlank()) add(card.title to "Title")
            resolvedAddresses.forEach { add(it.value to it.label) }
            resolvedWebsites.forEach { add(it to "Website") }
            card.internetCalls.forEach { add(it to "Internet call") }
            card.dates.forEach { add(it.value to it.label) }
            card.relationships.forEach { add(it.value to it.label) }
            if (card.im.isNotBlank()) add(card.im to card.imLabel)
            if (card.nickname.isNotBlank()) add(card.nickname to "Nickname")
            if (card.note.isNotBlank()) add(card.note to "Notes")
        }
    }

    GlassBackground(
        Modifier
            .fillMaxSize()
            .pointerInput(Unit) { detectTapGestures { } },
    ) {
        Column(Modifier.fillMaxSize().systemBarsPadding()) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = cs.onSurface)
                }
                Text("My card", fontSize = 20.sp, fontWeight = FontWeight.Light, color = cs.onSurface)
            }

            Column(
                Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Spacer(Modifier.height(6.dp))
                Avatar(card.name, null, 82.dp)
                Spacer(Modifier.height(10.dp))
                Text(card.name, fontSize = 21.sp, fontWeight = FontWeight.Medium, color = cs.onSurface)
                Spacer(Modifier.height(16.dp))

                Column(Modifier.fillMaxWidth().glassSurface(RoundedCornerShape(22.dp), elevation = 0.dp)) {
                    Column(
                        Modifier.fillMaxWidth().padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        qrBitmap?.let { bmp ->
                            Box(
                                Modifier
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Color.White)
                                    .padding(10.dp),
                            ) {
                                Image(
                                    bitmap = bmp,
                                    contentDescription = "My Card QR",
                                    modifier = Modifier.size(210.dp),
                                )
                            }
                        }
                    }

                    if (detailRows.isEmpty()) {
                        HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.35f))
                        Text(
                            "Tap Edit below to fill out your profile card.",
                            fontSize = 13.sp,
                            color = cs.onSurfaceVariant,
                            modifier = Modifier.padding(18.dp),
                        )
                    } else {
                        detailRows.forEach { (value, label) ->
                            HorizontalDivider(
                                modifier = Modifier.padding(horizontal = 18.dp),
                                thickness = 0.6.dp,
                                color = cs.outlineVariant.copy(alpha = 0.35f),
                            )
                            Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp)) {
                                Text(value, fontSize = 15.sp, color = cs.onSurface)
                                Spacer(Modifier.height(2.dp))
                                Text(label, fontSize = 12.sp, color = cs.onSurfaceVariant)
                            }
                        }
                    }
                }

                Spacer(Modifier.height(24.dp))
            }

            HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.35f))
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                BottomCardAction(
                    label = "Edit",
                    onClick = { editing = true },
                    icon = { Icon(Icons.Default.Edit, contentDescription = "Edit", tint = cs.onSurface, modifier = Modifier.size(20.dp)) },
                )
                BottomCardAction(
                    label = "Share",
                    onClick = {
                        val share = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, vCard)
                        }
                        if (!context.tryStartActivity(Intent.createChooser(share, "Share My Card"))) {
                            onMessage("Couldn't share My Card")
                        }
                    },
                    icon = { Icon(Icons.Default.Share, contentDescription = "Share", tint = cs.onSurface, modifier = Modifier.size(20.dp)) },
                )
            }
        }
    }
}

@Composable
private fun BottomCardAction(label: String, onClick: () -> Unit, icon: @Composable () -> Unit) {
    Column(
        Modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        icon()
        Spacer(Modifier.height(4.dp))
        Text(label, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}