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
    data object PaymentForm : NavRoutes("payment_form?clientId={clientId}") {
        fun createRoute(clientId: String? = null) = if (clientId != null) "payment_form?clientId=$clientId" else "payment_form"
    }
    data object AppointmentList : NavRoutes("appointment_list")
    data object AppointmentForm : NavRoutes("appointment_form?clientId={clientId}") {
        fun createRoute(clientId: String? = null) = if (clientId != null) "appointment_form?clientId=$clientId" else "appointment_form"
    }
    data object Profile : NavRoutes("profile")
}
