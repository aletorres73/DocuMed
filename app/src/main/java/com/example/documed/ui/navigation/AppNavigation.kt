package com.example.documed.ui.navigation

import androidx.compose.runtime.Composable
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.example.documed.ui.screens.appointments.*
import com.example.documed.ui.screens.auth.*
import com.example.documed.ui.screens.clients.*
import com.example.documed.ui.screens.dashboard.*
import com.example.documed.ui.screens.evolutions.*
import com.example.documed.ui.screens.payments.*

@Composable
fun AppNavigation(
    navController: NavHostController,
    authViewModel: AuthViewModel = hiltViewModel(),
    dashboardViewModel: DashboardViewModel = hiltViewModel(),
    clientViewModel: ClientViewModel = hiltViewModel(),
    evolutionViewModel: EvolutionViewModel = hiltViewModel(),
    paymentViewModel: PaymentViewModel = hiltViewModel(),
    appointmentViewModel: AppointmentViewModel = hiltViewModel()
) {
    NavHost(
        navController = navController,
        startDestination = NavRoutes.Dashboard.route
    ) {
        composable(NavRoutes.Login.route) {
            LoginScreen(
                viewModel = authViewModel,
                onLoginSuccess = {
                    navController.navigate(NavRoutes.Dashboard.route) {
                        popUpTo(NavRoutes.Login.route) { inclusive = true }
                    }
                },
                onNavigateToRegister = {
                    navController.navigate(NavRoutes.Register.route)
                }
            )
        }

        composable(NavRoutes.Register.route) {
            RegisterScreen(
                viewModel = authViewModel,
                onRegisterSuccess = {
                    navController.navigate(NavRoutes.Dashboard.route) {
                        popUpTo(NavRoutes.Register.route) { inclusive = true }
                    }
                },
                onNavigateToLogin = {
                    navController.popBackStack()
                }
            )
        }

        composable(NavRoutes.Dashboard.route) {
            DashboardScreen(
                dashboardViewModel = dashboardViewModel,
                authViewModel = authViewModel,
                onNavigateToClients = { navController.navigate(NavRoutes.ClientList.route) },
                onNavigateToNewClient = { navController.navigate(NavRoutes.ClientForm.createRoute()) },
                onNavigateToAppointments = { navController.navigate(NavRoutes.AppointmentList.route) },
                onNavigateToNewAppointment = { navController.navigate(NavRoutes.AppointmentForm.createRoute()) },
                onNavigateToPayments = { navController.navigate(NavRoutes.PaymentList.route) },
                onNavigateToNewPayment = { navController.navigate(NavRoutes.PaymentForm.createRoute()) },
                onLogout = {
                    authViewModel.logout()
                    navController.navigate(NavRoutes.Login.route) {
                        popUpTo(0) { inclusive = true }
                    }
                }
            )
        }

        composable(NavRoutes.ClientList.route) {
            ClientListScreen(
                viewModel = clientViewModel,
                onClientSelected = { clientId ->
                    navController.navigate(NavRoutes.ClientDetail.createRoute(clientId))
                },
                onAddClient = {
                    navController.navigate(NavRoutes.ClientForm.createRoute())
                },
                onBack = { navController.popBackStack() }
            )
        }

        composable(NavRoutes.ClientForm.route) {
            ClientFormScreen(
                viewModel = clientViewModel,
                onDone = { navController.popBackStack() },
                onBack = { navController.popBackStack() }
            )
        }

        composable(
            route = NavRoutes.ClientDetail.route,
            arguments = listOf(navArgument("clientId") { type = NavType.StringType })
        ) { backStackEntry ->
            val clientId = backStackEntry.arguments?.getString("clientId") ?: ""
            ClientDetailScreen(
                clientId = clientId,
                viewModel = clientViewModel,
                onNavigateToEvolutions = { id -> navController.navigate(NavRoutes.EvolutionList.createRoute(id)) },
                onNavigateToNewEvolution = { id -> navController.navigate(NavRoutes.EvolutionForm.createRoute(id)) },
                onNavigateToNewPayment = { id -> navController.navigate(NavRoutes.PaymentForm.createRoute(id)) },
                onNavigateToNewAppointment = { id -> navController.navigate(NavRoutes.AppointmentForm.createRoute(id)) },
                onBack = { navController.popBackStack() }
            )
        }

        composable(
            route = NavRoutes.EvolutionList.route,
            arguments = listOf(navArgument("clientId") { type = NavType.StringType })
        ) { backStackEntry ->
            val clientId = backStackEntry.arguments?.getString("clientId") ?: ""
            EvolutionListScreen(
                clientId = clientId,
                evolutionViewModel = evolutionViewModel,
                clientViewModel = clientViewModel,
                onAddEvolution = { navController.navigate(NavRoutes.EvolutionForm.createRoute(clientId)) },
                onBack = { navController.popBackStack() }
            )
        }

        composable(
            route = NavRoutes.EvolutionForm.route,
            arguments = listOf(navArgument("clientId") { type = NavType.StringType })
        ) { backStackEntry ->
            val clientId = backStackEntry.arguments?.getString("clientId") ?: ""
            EvolutionFormScreen(
                clientId = clientId,
                evolutionViewModel = evolutionViewModel,
                clientViewModel = clientViewModel,
                onDone = { navController.popBackStack() },
                onBack = { navController.popBackStack() }
            )
        }

        composable(NavRoutes.PaymentList.route) {
            PaymentListScreen(
                paymentViewModel = paymentViewModel,
                onAddPayment = { navController.navigate(NavRoutes.PaymentForm.createRoute()) },
                onBack = { navController.popBackStack() }
            )
        }

        composable(
            route = NavRoutes.PaymentForm.route,
            arguments = listOf(navArgument("clientId") { type = NavType.StringType; nullable = true })
        ) { backStackEntry ->
            val clientId = backStackEntry.arguments?.getString("clientId")
            PaymentFormScreen(
                clientId = clientId,
                paymentViewModel = paymentViewModel,
                clientViewModel = clientViewModel,
                onDone = { navController.popBackStack() },
                onBack = { navController.popBackStack() }
            )
        }

        composable(NavRoutes.AppointmentList.route) {
            AppointmentListScreen(
                appointmentViewModel = appointmentViewModel,
                onAddAppointment = { navController.navigate(NavRoutes.AppointmentForm.createRoute()) },
                onBack = { navController.popBackStack() }
            )
        }

        composable(
            route = NavRoutes.AppointmentForm.route,
            arguments = listOf(navArgument("clientId") { type = NavType.StringType; nullable = true })
        ) { backStackEntry ->
            val clientId = backStackEntry.arguments?.getString("clientId")
            AppointmentFormScreen(
                clientId = clientId,
                appointmentViewModel = appointmentViewModel,
                clientViewModel = clientViewModel,
                onDone = { navController.popBackStack() },
                onBack = { navController.popBackStack() }
            )
        }
    }
}
