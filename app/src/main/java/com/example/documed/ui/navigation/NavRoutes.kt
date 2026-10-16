package com.example.documed.ui.navigation

sealed class NavRoutes(val route: String) {
    data object Login : NavRoutes("login")
    data object Register : NavRoutes("register")
    data object TenantSetup : NavRoutes("tenant_setup")
    data object Dashboard : NavRoutes("dashboard")
    data object ClientList : NavRoutes("client_list")
    data object ClientForm : NavRoutes("client_form?clientId={clientId}") {
        fun createRoute(clientId: String? = null) = if (clientId != null) "client_form?clientId=$clientId" else "client_form"
    }
    data object ClientDetail : NavRoutes("client_detail/{clientId}") {
        fun createRoute(clientId: String) = "client_detail/$clientId"
    }
    data object ClientAccount : NavRoutes("client_account/{clientId}") {
        fun createRoute(clientId: String) = "client_account/$clientId"
    }
    data object EvolutionList : NavRoutes("evolution_list/{clientId}") {
        fun createRoute(clientId: String) = "evolution_list/$clientId"
    }
    data object EvolutionDetail : NavRoutes("evolution_detail/{clientId}/{evolutionId}") {
        fun createRoute(clientId: String, evolutionId: String) = "evolution_detail/$clientId/$evolutionId"
    }
    data object EvolutionForm : NavRoutes("evolution_form/{clientId}?evolutionId={evolutionId}") {
        fun createRoute(clientId: String, evolutionId: String? = null) = if (evolutionId != null) "evolution_form/$clientId?evolutionId=$evolutionId" else "evolution_form/$clientId"
    }
    data object PaymentList : NavRoutes("payment_list")
    data object PaymentForm : NavRoutes("payment_form?clientId={clientId}&amount={amount}&concept={concept}&chargeId={chargeId}") {
        fun createRoute(clientId: String? = null, amount: Double? = null, concept: String? = null, chargeId: String? = null): String {
            val params = mutableListOf<String>()
            if (!clientId.isNullOrEmpty()) params.add("clientId=$clientId")
            if (amount != null && amount > 0) params.add("amount=$amount")
            if (!concept.isNullOrEmpty()) params.add("concept=${android.net.Uri.encode(concept)}")
            if (!chargeId.isNullOrEmpty()) params.add("chargeId=$chargeId")
            return if (params.isNotEmpty()) "payment_form?" + params.joinToString("&") else "payment_form"
        }
    }
    data object AppointmentList : NavRoutes("appointment_list")
    data object AppointmentForm : NavRoutes("appointment_form?clientId={clientId}") {
        fun createRoute(clientId: String? = null) = if (clientId != null) "appointment_form?clientId=$clientId" else "appointment_form"
    }
    data object Profile : NavRoutes("profile")
    data object SubscriptionPlans : NavRoutes("subscription_plans")
}
