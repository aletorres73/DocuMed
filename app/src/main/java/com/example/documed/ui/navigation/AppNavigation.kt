package com.example.documed.ui.navigation

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.navArgument
import com.example.documed.ui.screens.account.*
import com.example.documed.ui.screens.appointments.*
import com.example.documed.ui.screens.auth.*
import com.example.documed.ui.screens.clients.*
import com.example.documed.ui.screens.dashboard.*
import com.example.documed.ui.screens.evolutions.*
import com.example.documed.ui.screens.payments.*
import com.example.documed.ui.screens.profile.ProfileScreen
import com.example.documed.ui.screens.profile.ProfileViewModel
import com.example.documed.ui.screens.profile.SubscriptionPlansScreen
import com.example.documed.ui.screens.profile.SubscriptionViewModel
import com.example.documed.ui.screens.update.AppUpdateDialog
import com.example.documed.ui.screens.update.AppUpdateViewModel
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext

@Composable
fun AppNavigation(
    navController: NavHostController,
    authViewModel: AuthViewModel = hiltViewModel(),
    dashboardViewModel: DashboardViewModel = hiltViewModel(),
    clientViewModel: ClientViewModel = hiltViewModel(),
    evolutionViewModel: EvolutionViewModel = hiltViewModel(),
    paymentViewModel: PaymentViewModel = hiltViewModel(),
    appointmentViewModel: AppointmentViewModel = hiltViewModel(),
    accountViewModel: AccountViewModel = hiltViewModel(),
    profileViewModel: ProfileViewModel = hiltViewModel(),
    subscriptionViewModel: SubscriptionViewModel = hiltViewModel(),
    appUpdateViewModel: AppUpdateViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val updateUiState by appUpdateViewModel.uiState.collectAsState()
    val isLoggedIn by authViewModel.isLoggedIn.collectAsState()

    AppUpdateDialog(
        uiState = updateUiState,
        onStartDownload = { appUpdateViewModel.startDownload(context) },
        onDismiss = { appUpdateViewModel.dismissDialog() },
        onClearError = { appUpdateViewModel.clearError() }
    )
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    // Global Auth Guard: Redirect based on authentication state
    LaunchedEffect(isLoggedIn, currentRoute) {
        if (currentRoute == null) return@LaunchedEffect
        when (isLoggedIn) {
            true -> {
                if (currentRoute == NavRoutes.Login.route) {
                    navController.navigate(NavRoutes.Dashboard.route) {
                        popUpTo(NavRoutes.Login.route) { inclusive = true }
                    }
                }
            }
            false -> {
                if (currentRoute != NavRoutes.Login.route && currentRoute != NavRoutes.Register.route) {
                    navController.navigate(NavRoutes.Login.route) {
                        popUpTo(0) { inclusive = true }
                    }
                }
            }
            null -> {
                // Initial auth state check
            }
        }
    }

    if (isLoggedIn == null) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
        }
        return
    }

    // Routes that should show the bottom bar
    val bottomBarRoutes = listOf(
        NavRoutes.Dashboard.route,
        NavRoutes.AppointmentList.route,
        NavRoutes.ClientList.route,
        NavRoutes.PaymentList.route,
        NavRoutes.Profile.route
    )

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (currentRoute in bottomBarRoutes) {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    tonalElevation = 6.dp
                ) {
                    NavigationBarItem(
                        icon = { Icon(Icons.Filled.Home, contentDescription = "Dashboard") },
                        label = { Text("Inicio", style = MaterialTheme.typography.labelSmall) },
                        selected = currentRoute == NavRoutes.Dashboard.route,
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.primary,
                            selectedTextColor = MaterialTheme.colorScheme.primary,
                            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                        ),
                        onClick = {
                            navController.navigate(NavRoutes.Dashboard.route) {
                                popUpTo(NavRoutes.Dashboard.route) { inclusive = false }
                                launchSingleTop = true
                            }
                        }
                    )
                    NavigationBarItem(
                        icon = { Icon(Icons.Filled.DateRange, contentDescription = "Turnos") },
                        label = { Text("Turnos", style = MaterialTheme.typography.labelSmall) },
                        selected = currentRoute == NavRoutes.AppointmentList.route,
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.primary,
                            selectedTextColor = MaterialTheme.colorScheme.primary,
                            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                        ),
                        onClick = {
                            navController.navigate(NavRoutes.AppointmentList.route) {
                                popUpTo(NavRoutes.Dashboard.route) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        }
                    )
                    NavigationBarItem(
                        icon = { Icon(Icons.Filled.Person, contentDescription = "Clientes") },
                        label = { Text("Clientes", style = MaterialTheme.typography.labelSmall) },
                        selected = currentRoute == NavRoutes.ClientList.route,
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.primary,
                            selectedTextColor = MaterialTheme.colorScheme.primary,
                            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                        ),
                        onClick = {
                            navController.navigate(NavRoutes.ClientList.route) {
                                popUpTo(NavRoutes.Dashboard.route) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        }
                    )
                    NavigationBarItem(
                        icon = { Icon(Icons.Filled.ShoppingCart, contentDescription = "Pagos") },
                        label = { Text("Pagos", style = MaterialTheme.typography.labelSmall) },
                        selected = currentRoute == NavRoutes.PaymentList.route,
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.primary,
                            selectedTextColor = MaterialTheme.colorScheme.primary,
                            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                        ),
                        onClick = {
                            navController.navigate(NavRoutes.PaymentList.route) {
                                popUpTo(NavRoutes.Dashboard.route) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        }
                    )
                    NavigationBarItem(
                        icon = { Icon(Icons.Filled.Settings, contentDescription = "Perfil") },
                        label = { Text("Perfil", style = MaterialTheme.typography.labelSmall) },
                        selected = currentRoute == NavRoutes.Profile.route,
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.primary,
                            selectedTextColor = MaterialTheme.colorScheme.primary,
                            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                        ),
                        onClick = {
                            navController.navigate(NavRoutes.Profile.route) {
                                popUpTo(NavRoutes.Dashboard.route) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        }
                    )
                }
            }
        }
    ) { paddingValues ->
        NavHost(
            navController = navController,
            startDestination = NavRoutes.Login.route,
            modifier = Modifier.padding(bottom = paddingValues.calculateBottomPadding())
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
                    onNavigateToClients = { navController.navigate(NavRoutes.ClientList.route) },
                    onNavigateToNewClient = { navController.navigate(NavRoutes.ClientForm.createRoute()) },
                    onNavigateToAppointments = { navController.navigate(NavRoutes.AppointmentList.route) },
                    onNavigateToNewAppointment = { navController.navigate(NavRoutes.AppointmentForm.createRoute()) },
                    onNavigateToPayments = { navController.navigate(NavRoutes.PaymentList.route) },
                    onNavigateToNewPayment = { navController.navigate(NavRoutes.PaymentForm.createRoute()) }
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
                    onBack = { } // Sin uso en root
                )
            }

            composable(
                route = NavRoutes.ClientForm.route,
                arguments = listOf(navArgument("clientId") { type = NavType.StringType; nullable = true })
            ) { backStackEntry ->
                val clientId = backStackEntry.arguments?.getString("clientId")
                ClientFormScreen(
                    clientId = clientId,
                    viewModel = clientViewModel,
                    onDone = { navController.popBackStack() },
                    onBack = { navController.popBackStack() },
                    onNavigateToSubscription = { navController.navigate(NavRoutes.SubscriptionPlans.route) }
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
                    appointmentViewModel = appointmentViewModel,
                    onNavigateToEditClient = { id -> navController.navigate(NavRoutes.ClientForm.createRoute(id)) },
                    onNavigateToAccount = { id -> navController.navigate(NavRoutes.ClientAccount.createRoute(id)) },
                    onNavigateToEvolutions = { id -> navController.navigate(NavRoutes.EvolutionList.createRoute(id)) },
                    onNavigateToNewEvolution = { id -> navController.navigate(NavRoutes.EvolutionForm.createRoute(id)) },
                    onNavigateToNewAppointment = { id -> navController.navigate(NavRoutes.AppointmentForm.createRoute(id)) },
                    onBack = { navController.popBackStack() }
                )
            }

            composable(
                route = NavRoutes.ClientAccount.route,
                arguments = listOf(navArgument("clientId") { type = NavType.StringType })
            ) { backStackEntry ->
                val clientId = backStackEntry.arguments?.getString("clientId") ?: ""
                AccountLedgerScreen(
                    clientId = clientId,
                    viewModel = accountViewModel,
                    onNavigateToNewPayment = { id, amount, concept, chargeId ->
                        navController.navigate(NavRoutes.PaymentForm.createRoute(id, amount, concept, chargeId))
                    },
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
                    onEvolutionSelected = { id -> navController.navigate(NavRoutes.EvolutionDetail.createRoute(clientId, id)) },
                    onAddEvolution = { navController.navigate(NavRoutes.EvolutionForm.createRoute(clientId)) },
                    onBack = { navController.popBackStack() }
                )
            }
            
            composable(
                route = NavRoutes.EvolutionDetail.route,
                arguments = listOf(
                    navArgument("clientId") { type = NavType.StringType },
                    navArgument("evolutionId") { type = NavType.StringType }
                )
            ) { backStackEntry ->
                val clientId = backStackEntry.arguments?.getString("clientId") ?: ""
                val evolutionId = backStackEntry.arguments?.getString("evolutionId") ?: ""
                EvolutionDetailScreen(
                    clientId = clientId,
                    evolutionId = evolutionId,
                    evolutionViewModel = evolutionViewModel,
                    clientViewModel = clientViewModel,
                    onEdit = { navController.navigate(NavRoutes.EvolutionForm.createRoute(clientId, evolutionId)) },
                    onBack = { navController.popBackStack() }
                )
            }

            composable(
                route = NavRoutes.EvolutionForm.route,
                arguments = listOf(
                    navArgument("clientId") { type = NavType.StringType },
                    navArgument("evolutionId") { type = NavType.StringType; nullable = true }
                )
            ) { backStackEntry ->
                val clientId = backStackEntry.arguments?.getString("clientId") ?: ""
                val evolutionId = backStackEntry.arguments?.getString("evolutionId")
                EvolutionFormScreen(
                    clientId = clientId,
                    evolutionId = evolutionId,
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
                    onBack = { } // Sin uso en root
                )
            }

            composable(
                route = NavRoutes.PaymentForm.route,
                arguments = listOf(
                    navArgument("clientId") { type = NavType.StringType; nullable = true },
                    navArgument("amount") { type = NavType.FloatType; defaultValue = 0f },
                    navArgument("concept") { type = NavType.StringType; nullable = true },
                    navArgument("chargeId") { type = NavType.StringType; nullable = true }
                )
            ) { backStackEntry ->
                val clientId = backStackEntry.arguments?.getString("clientId")
                val rawAmount = backStackEntry.arguments?.getFloat("amount")?.toDouble()
                val initialAmount = if (rawAmount != null && rawAmount > 0) rawAmount else null
                val initialConcept = backStackEntry.arguments?.getString("concept")
                val chargeId = backStackEntry.arguments?.getString("chargeId")
                PaymentFormScreen(
                    clientId = clientId,
                    initialAmount = initialAmount,
                    initialConcept = initialConcept,
                    initialChargeId = chargeId,
                    paymentViewModel = paymentViewModel,
                    clientViewModel = clientViewModel,
                    onDone = { navController.popBackStack() },
                    onBack = { navController.popBackStack() }
                )
            }

            composable(NavRoutes.AppointmentList.route) {
                AppointmentListScreen(
                    appointmentViewModel = appointmentViewModel,
                    clientViewModel = clientViewModel,
                    onAddAppointment = { navController.navigate(NavRoutes.AppointmentForm.createRoute()) },
                    onBack = { } // Sin uso en root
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
                    onBack = { navController.popBackStack() },
                    onNavigateToSubscription = { navController.navigate(NavRoutes.SubscriptionPlans.route) }
                )
            }

            composable(NavRoutes.Profile.route) {
                ProfileScreen(
                    viewModel = profileViewModel,
                    onNavigateToSubscriptionPlans = {
                        navController.navigate(NavRoutes.SubscriptionPlans.route)
                    },
                    onLogout = {
                        authViewModel.logout()
                        navController.navigate(NavRoutes.Login.route) {
                            popUpTo(0) { inclusive = true }
                        }
                    }
                )
            }

            composable(NavRoutes.SubscriptionPlans.route) {
                SubscriptionPlansScreen(
                    viewModel = subscriptionViewModel,
                    onBack = { navController.popBackStack() }
                )
            }
        }
    }
}
