package com.example.ui.screens

import com.example.ui.components.dpadKeyboardOnOk
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.LicenseRecordEntity
import com.example.data.services.CommercialOffer
import com.example.i18n.LocalStrings
import com.example.ui.components.RoyalGlassCard
import com.example.ui.components.RubricIdentityBanner
import com.example.ui.components.RubricVisualSpec
import androidx.compose.foundation.BorderStroke
import com.example.ui.theme.RoyalBlueDeep
import com.example.ui.theme.RoyalBluePrimary
import com.example.ui.theme.SilverBorder
import com.example.ui.theme.SilverCrisp
import com.example.ui.theme.SilverMuted
import com.example.ui.theme.SilverText
import com.example.ui.theme.StatusEmerald
import com.example.ui.theme.SubtleGold
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun StoreScreen(
    offers: List<CommercialOffer>,
    licenses: List<LicenseRecordEntity>,
    onActivateCode: (String) -> Unit,
    onSelectOffer: (CommercialOffer) -> Unit,
    onOpenSupport: () -> Unit
) {
    val strings = LocalStrings.current
    var activationCode by remember { mutableStateOf("") }
    val dateFmt = remember { SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()) }
    val activeLicense = remember(licenses) {
        licenses.firstOrNull { it.status == "ACTIVE" && it.endAt > System.currentTimeMillis() }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            RubricIdentityBanner(
                spec = RubricVisualSpec.STORE,
                title = strings.storeOffersTitle,
                subtitle = "Licences logicielles du lecteur — sans contenu IPTV inclus"
            )
        }

        if (activeLicense != null) {
            item {
                RoyalGlassCard(highlightAccent = true, modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("LICENCE ACTIVE : ${activeLicense.planName}", style = MaterialTheme.typography.titleLarge, color = SubtleGold)
                        Text("Clé : ${activeLicense.licenseKey}", style = MaterialTheme.typography.labelSmall, color = SilverCrisp)
                        Text(
                            "Valide du ${dateFmt.format(Date(activeLicense.startAt))} au ${dateFmt.format(Date(activeLicense.endAt))} • ${activeLicense.devicesAllowed} appareil(s)",
                            style = MaterialTheme.typography.bodyMedium,
                            color = SilverCrisp
                        )
                        Text("Reçu : ${activeLicense.receiptRef}", style = MaterialTheme.typography.labelSmall, color = SilverText)
                    }
                }
            }
        }

        // License Activation Code Box
        item {
            RoyalGlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.VpnKey, contentDescription = null, tint = SubtleGold)
                        Text(strings.activateLicense, style = MaterialTheme.typography.titleMedium, color = SilverCrisp)
                    }
                    OutlinedTextField(
                        value = activationCode,
                        onValueChange = { activationCode = it },
                        label = { Text(strings.activationCodeHint) },
                        singleLine = true,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.dpadKeyboardOnOk()
                            .fillMaxWidth()
                            .testTag("license_code_input")
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            enabled = activationCode.isNotBlank(),
                            onClick = { onActivateCode(activationCode) },
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(containerColor = RoyalBluePrimary, contentColor = SilverCrisp),
                            modifier = Modifier.testTag("activate_license_button")
                        ) {
                            Text("Vérifier et Activer", fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = onOpenSupport,
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.dp, SilverBorder)
                        ) {
                            Text("Assistance commerciale", color = SilverCrisp)
                        }
                    }
                }
            }
        }

        // Commercial Offers
        items(offers, key = { it.id }) { offer ->
            RoyalGlassCard(highlightAccent = offer.isHighlighted, modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(offer.name, style = MaterialTheme.typography.titleLarge, color = SilverCrisp)
                        Surface(color = if (offer.isHighlighted) SubtleGold else RoyalBluePrimary, shape = RoundedCornerShape(50)) {
                            Text(
                                offer.priceLabel,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (offer.isHighlighted) RoyalBlueDeep else SilverCrisp,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                            )
                        }
                    }
                    Text(offer.description, style = MaterialTheme.typography.bodyMedium, color = SilverText)
                    Text("${offer.devicesAllowed} appareil(s) • ${offer.renewalTerms}", style = MaterialTheme.typography.labelSmall, color = SubtleGold)
                    offer.features.forEach { feat ->
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Default.Check, contentDescription = null, tint = StatusEmerald)
                            Text(feat, style = MaterialTheme.typography.bodyMedium, color = SilverCrisp)
                        }
                    }
                    Button(
                        onClick = { onSelectOffer(offer) },
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(containerColor = RoyalBluePrimary, contentColor = SilverCrisp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Choisir ${offer.name}")
                    }
                }
            }
        }

        // Honest Payment Gateway Notice
        item {
            RoyalGlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Info, contentDescription = null, tint = SubtleGold)
                    Text(strings.paymentNotConnectedNote, style = MaterialTheme.typography.bodyMedium, color = SilverText)
                }
            }
        }

        // Purchase History & Receipts
        if (licenses.isNotEmpty()) {
            item {
                Text(strings.purchaseHistory, style = MaterialTheme.typography.titleLarge, color = SilverCrisp)
            }
            items(licenses, key = { it.id }) { rec ->
                RoyalGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Default.ReceiptLong, contentDescription = null, tint = SubtleGold)
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${rec.planName} • ${rec.priceLabel}", style = MaterialTheme.typography.titleMedium, color = SilverCrisp)
                            Text("Reçu ${rec.receiptRef} • ${rec.paymentProvider}", style = MaterialTheme.typography.bodyMedium, color = SilverMuted)
                        }
                        Text(rec.status, style = MaterialTheme.typography.labelSmall, color = StatusEmerald)
                    }
                }
            }
        }
    }
}
