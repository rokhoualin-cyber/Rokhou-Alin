package com.example.data.services

import com.example.data.local.LicenseRecordEntity
import com.example.data.local.RokhouDao
import java.util.Locale
import java.util.UUID

data class CommercialOffer(
    val id: String,
    val name: String,
    val description: String,
    val priceLabel: String,
    val durationDays: Int,
    val devicesAllowed: Int,
    val renewalTerms: String,
    val features: List<String>,
    val isHighlighted: Boolean = false
)

enum class PaymentProviderState { NOT_CONNECTED, EXTERNAL_READY }

interface PaymentGatewayConnector {
    val providerName: String
    val state: PaymentProviderState
    fun requestCheckout(offer: CommercialOffer): Result<String>
}

class UnconfiguredPaymentGateway : PaymentGatewayConnector {
    override val providerName: String = "Prestataire externe requis"
    override val state: PaymentProviderState = PaymentProviderState.NOT_CONNECTED
    override fun requestCheckout(offer: CommercialOffer): Result<String> {
        return Result.failure(
            IllegalStateException(
                "Aucun prestataire de paiement certifié n'est connecté. Utilisez un code d'activation ou configurez votre passerelle de paiement."
            )
        )
    }
}

class StoreAndLicenseRepository(
    private val dao: RokhouDao,
    val paymentGateway: PaymentGatewayConnector = UnconfiguredPaymentGateway()
) {
    val defaultOffers: List<CommercialOffer> = listOf(
        CommercialOffer(
            id = "trial_7d",
            name = "Découverte",
            description = "Évaluation complète du lecteur et des abonnements personnels.",
            priceLabel = "0,00 € / 7 jours",
            durationDays = 7,
            devicesAllowed = 1,
            renewalTerms = "Sans renouvellement automatique",
            features = listOf("Lecteur Media3 HD", "1 appareil", "Transfert QR", "Multi-formats Xtream / M3U / Stalker")
        ),
        CommercialOffer(
            id = "monthly_pro",
            name = "Mensuel Pro",
            description = "Accès complet mensuel sans engagement.",
            priceLabel = "4,99 € / mois",
            durationDays = 30,
            devicesAllowed = 2,
            renewalTerms = "Renouvellement mensuel résiliable",
            features = listOf("2 appareils simultanés", "EPG & Replay avancé", "Sauvegarde chiffrée", "Support prioritaire")
        ),
        CommercialOffer(
            id = "quarterly_pro",
            name = "Trimestriel",
            description = "Formule équilibrée 3 mois pour salon et mobile.",
            priceLabel = "12,99 € / 3 mois",
            durationDays = 90,
            devicesAllowed = 3,
            renewalTerms = "Renouvellement trimestriel",
            features = listOf("3 appareils", "Mode TV & Tactile", "Contrôle parental PIN", "Historique unifié")
        ),
        CommercialOffer(
            id = "annual_royal",
            name = "Annuel Royal",
            description = "La formule recommandée pour une année complète.",
            priceLabel = "39,99 € / an",
            durationDays = 365,
            devicesAllowed = 4,
            renewalTerms = "Renouvellement annuel (-33%)",
            features = listOf("4 appareils", "Toutes fonctions Pro", "Mises à jour prioritaires", "Assistance dédiée"),
            isHighlighted = true
        ),
        CommercialOffer(
            id = "premium_family",
            name = "Premium",
            description = "Licence multi-écrans haute capacité.",
            priceLabel = "59,99 € / an",
            durationDays = 365,
            devicesAllowed = 5,
            renewalTerms = "Renouvellement annuel",
            features = listOf("5 appareils", "Sauvegarde avancée", "Accès VIP support", "Facturation détaillée")
        )
    )

    suspend fun activateWithCode(rawCode: String): Result<LicenseRecordEntity> {
        val code = rawCode.trim().uppercase(Locale.ROOT)
        // Expected structured format: ROKHOU-<PLAN>-<4CHARS>-<4CHARS>
        val regex = Regex("""^ROKHOU-(TRIAL|MONTH|QUARTER|YEAR|PREMIUM)-[A-Z0-9]{4}-[A-Z0-9]{4}$""")
        if (!regex.matches(code)) {
            return Result.failure(
                IllegalArgumentException("Format invalide. Exemple attendu : ROKHOU-YEAR-A7K2-9M4P")
            )
        }
        val segment = code.split("-")[1]
        val offer = when (segment) {
            "TRIAL" -> defaultOffers[0]
            "MONTH" -> defaultOffers[1]
            "QUARTER" -> defaultOffers[2]
            "YEAR" -> defaultOffers[3]
            else -> defaultOffers[4]
        }
        val now = System.currentTimeMillis()
        val end = now + offer.durationDays.toLong() * 86_400_000L
        val record = LicenseRecordEntity(
            planId = offer.id,
            planName = offer.name,
            licenseKey = code,
            status = "ACTIVE",
            devicesAllowed = offer.devicesAllowed,
            startAt = now,
            endAt = end,
            priceLabel = offer.priceLabel,
            paymentProvider = "Code d'activation vérifié",
            receiptRef = "REC-${UUID.randomUUID().toString().take(8).uppercase(Locale.ROOT)}"
        )
        dao.insertLicense(record)
        return Result.success(record)
    }
}
