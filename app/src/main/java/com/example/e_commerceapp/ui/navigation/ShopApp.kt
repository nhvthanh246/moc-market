package com.example.e_commerceapp.ui.navigation

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.*
import androidx.navigation.navArgument
import com.example.e_commerceapp.app.AppViewModel
import com.example.e_commerceapp.ui.common.ActionErrorDialog
import com.example.e_commerceapp.ui.common.ActionLoadingIndicator
import com.example.e_commerceapp.ui.common.ConnectionErrorBanner
import com.example.e_commerceapp.ui.feature.catalog.*
import com.example.e_commerceapp.ui.feature.productdetail.*
import com.example.e_commerceapp.ui.feature.cart.*
import com.example.e_commerceapp.ui.feature.orders.*
import com.example.e_commerceapp.ui.feature.auth.*
import com.example.e_commerceapp.ui.feature.profile.*
import com.example.e_commerceapp.ui.feature.address.*
import com.example.e_commerceapp.ui.feature.shop.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShopApp(appViewModel: AppViewModel = viewModel()) {
    val container = appViewModel.container
    val catalog: CatalogViewModel = viewModel(factory = viewModelFactory {
        initializer { CatalogViewModel(container.products) }
    })
    val cart: CartViewModel = viewModel(factory = viewModelFactory {
        initializer { CartViewModel(container.cart, container.orders, container.account, container.vouchers) }
    })
    val orders: OrdersViewModel = viewModel(factory = viewModelFactory {
        initializer { OrdersViewModel(container.orders) }
    })
    val account: AccountViewModel = viewModel(factory = viewModelFactory {
        initializer { AccountViewModel(container.account) }
    })

    val allProducts by catalog.products.collectAsStateWithLifecycle()
    val stockUsed by catalog.stockUsed.collectAsStateWithLifecycle()
    val categories by catalog.categories.collectAsStateWithLifecycle()
    val shops by catalog.shops.collectAsStateWithLifecycle()
    val cartItems by cart.cart.collectAsStateWithLifecycle()
    val checkoutChoices by cart.choices.collectAsStateWithLifecycle()
    val allOrders by orders.orders.collectAsStateWithLifecycle()
    val reviews by orders.reviews.collectAsStateWithLifecycle()
    val accountState by account.account.collectAsStateWithLifecycle()
    val addresses by account.addresses.collectAsStateWithLifecycle()

    val catalogAction by catalog.action.collectAsStateWithLifecycle()
    val cartAction by cart.action.collectAsStateWithLifecycle()
    val orderAction by orders.action.collectAsStateWithLifecycle()
    val accountAction by account.action.collectAsStateWithLifecycle()
    val offline by container.offline.collectAsStateWithLifecycle()
    val retryingConnection by appViewModel.retrying.collectAsStateWithLifecycle()

    val products = customerVisibleProducts(allProducts, shops)
    val productStats = remember(allOrders) { buildProductStats(allOrders) }
    val myOrders = if (accountState.signedIn) {
        customerOrders(allOrders, accountState.profile.email)
    } else {
        emptyList()
    }

    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route ?: AppDestination.HOME

    fun selectTab(target: String) {
        nav.navigate(target) {
            popUpTo(nav.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun openProduct(productId: String) {
        nav.navigate("product/$productId")
    }

    fun clearAllErrors() {
        catalog.clearError()
        cart.clearError()
        orders.clearError()
        account.clearError()
    }

    val actions = listOf(catalogAction, cartAction, orderAction, accountAction)
    val failed = listOf(catalog to catalogAction, cart to cartAction, orders to orderAction, account to accountAction)
        .firstOrNull { (_, state) -> state.error != null }
    failed?.let { (failedViewModel, state) ->
        ActionErrorDialog(
            error = state.error.orEmpty(),
            onDismissError = ::clearAllErrors,
            onRetry = if (state.canRetry) {
                {
                    clearAllErrors()
                    failedViewModel.retry()
                }
            } else {
                null
            }
        )
    }

    Scaffold(
        topBar = {
            if (route !in AppDestination.tabs) {
                TopAppBar(
                    expandedHeight = 56.dp,
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                        navigationIconContentColor = MaterialTheme.colorScheme.onSurface
                    ),
                    title = { Text("Mộc Market", style = MaterialTheme.typography.titleMedium) },
                    navigationIcon = {
                        IconButton(onClick = { nav.popBackStack() }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, "Quay lại")
                        }
                    }
                )
            }
        },
        bottomBar = {
            if (route in AppDestination.tabs) {
                BottomNavigationBar(route, cartItems.sumOf { item -> item.quantity }, ::selectTab)
            }
        }
    ) { padding ->
        Box(Modifier.padding(padding).consumeWindowInsets(padding)) {
          Column(Modifier.fillMaxSize()) {
            if (offline) {
                ConnectionErrorBanner(retryingConnection, appViewModel::retryConnection)
            }
            NavHost(navController = nav, startDestination = AppDestination.HOME, modifier = Modifier.weight(1f)) {
                composable(AppDestination.HOME) {
                    CatalogScreen(products, categories, productStats, "home", ::openProduct, { nav.navigate(AppDestination.SEARCH) }, catalogAction.isLoading)
                }
                composable(AppDestination.CATEGORY) {
                    CatalogScreen(products, categories, productStats, "category", ::openProduct, { nav.navigate(AppDestination.SEARCH) }, catalogAction.isLoading)
                }
                composable(AppDestination.SEARCH) {
                    CatalogScreen(products, categories, productStats, "search", ::openProduct, {}, catalogAction.isLoading)
                }
                composable(AppDestination.PRODUCT, arguments = listOf(navArgument("id") { type = NavType.StringType })) { backStack ->
                    val productId = backStack.arguments?.getString("id")
                    val product = products.find { product -> product.id == productId }
                    ProductDetailScreen(
                        product = product,
                        stats = productStats[productId] ?: ProductStats(),
                        reviews = reviews.filter { review -> review.productId == productId },
                        stock = { variant -> variant.stock - (stockUsed[variant.id] ?: 0) },
                        add = cart::add,
                        cart = { selectTab(AppDestination.CART) },
                        openShop = { shopId -> nav.navigate("shop/$shopId") }
                    )
                }
                composable(AppDestination.SHOP, arguments = listOf(navArgument("id") { type = NavType.StringType })) { backStack ->
                    val shopId = backStack.arguments?.getString("id")
                    ShopScreen(
                        shop = shops.find { shop -> shop.id == shopId },
                        shopProducts = products.filter { product -> product.shopId == shopId },
                        stats = productStats,
                        open = ::openProduct
                    )
                }
                composable(AppDestination.CART) {
                    val cartActions = CartActions(
                        changeQuantity = cart::changeQuantity,
                        remove = cart::remove,
                        selectAddress = cart::selectAddress,
                        selectPayment = cart::selectPayment,
                        applyVoucher = cart::applyVoucher,
                        openAddresses = { nav.navigate(AppDestination.ADDRESSES) },
                        checkout = { cart.checkout { selectTab(AppDestination.ORDERS) } }
                    )
                    CartScreen(cartItems, addresses, checkoutChoices, cartActions)
                }
                composable(AppDestination.ORDERS) {
                    OrdersScreen(myOrders, products = allProducts) { id -> nav.navigate("order/$id") }
                }
                composable(AppDestination.ORDER, arguments = listOf(navArgument("id") { type = NavType.StringType })) { backStack ->
                    val orderId = backStack.arguments?.getString("id")
                    val order = myOrders.find { order -> order.id == orderId }
                    val orderActions = OrderDetailActions(
                        cancel = orders::cancel,
                        complete = orders::complete,
                        rate = orders::rate,
                        addReview = orders::addReview
                    )
                    OrderDetailScreen(order, reviews, orderActions, products = allProducts)
                }
                composable(AppDestination.ACCOUNT) {
                    AccountScreen(accountState, { target -> nav.navigate(target) }, account::logout)
                }
                composable(AppDestination.LOGIN) {
                    AuthScreen(
                        register = false,
                        submit = { _, email, _, password ->
                            account.login(email, password) { nav.popBackStack(AppDestination.ACCOUNT, false) }
                        },
                        switch = {
                            nav.navigate(AppDestination.REGISTER) {
                                popUpTo(AppDestination.LOGIN) { inclusive = true }
                            }
                        }
                    )
                }
                composable(AppDestination.REGISTER) {
                    AuthScreen(
                        register = true,
                        submit = { name, email, phone, password ->
                            account.register(name, email, phone, password) { nav.popBackStack(AppDestination.ACCOUNT, false) }
                        },
                        switch = {
                            nav.navigate(AppDestination.LOGIN) {
                                popUpTo(AppDestination.REGISTER) { inclusive = true }
                            }
                        }
                    )
                }
                composable(AppDestination.PROFILE) {
                    ProfileScreen(accountState.profile, account::saveProfile)
                }
                composable(AppDestination.ADDRESSES) {
                    val addressActions = AddressActions(
                        save = account::saveAddress,
                        delete = account::deleteAddress,
                        setDefault = account::setDefaultAddress
                    )
                    AddressScreen(addresses, addressActions)
                }
                composable(AppDestination.PASSWORD) {
                    ChangePasswordScreen(account::changePassword)
                }
                sellerGraph(container, nav)
                adminGraph(container, nav)
            }
          }
            if (actions.any { action -> action.isLoading }) {
                ActionLoadingIndicator()
            }
        }
    }
}
