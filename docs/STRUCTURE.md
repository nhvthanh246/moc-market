# Project Structure

## Purpose and scope

This is a single-module Android e-commerce prototype for a Mobile Programming course.
It uses Kotlin, Jetpack Compose, Material 3, Navigation Compose, and simple MVVM.
Customer, Seller, and Admin workflows currently use in-memory mock data.

There is no database, API client, real authentication, or real payment integration.
The refactor keeps the existing prototype screens and interactions while separating their responsibilities.

## Repository layout

```text
project/
├── app/
│   ├── build.gradle.kts
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml
│       │   ├── java/com/example/e_commerceapp/
│       │   │   ├── MainActivity.kt
│       │   │   ├── app/
│       │   │   ├── core/
│       │   │   │   ├── model/
│       │   │   │   └── util/
│       │   │   ├── data/
│       │   │   │   ├── repository/
│       │   │   │   └── mock/
│       │   │   └── ui/
│       │   │       ├── common/
│       │   │       ├── components/
│       │   │       ├── navigation/
│       │   │       ├── theme/
│       │   │       └── feature/
│       │   │           ├── catalog/
│       │   │           ├── productdetail/
│       │   │           ├── cart/
│       │   │           ├── orders/
│       │   │           ├── auth/
│       │   │           ├── profile/
│       │   │           ├── seller/
│       │   │           └── admin/
│       │   ├── res/
│       │   └── keepRules/
│       ├── test/
│       └── androidTest/
├── docs/
│   ├── topic proposal_vi.docx
│   ├── STRUCTURE.md
│   ├── PLAN.md
│   ├── IMAGE_CREDITS.md
│   └── database/        # schema.sql, test_schema.sql (PostgreSQL)
├── gradle/
│   ├── libs.versions.toml
│   └── wrapper/
├── build.gradle.kts
├── settings.gradle.kts
├── gradle.properties
├── gradlew
└── gradlew.bat
```

## Entry point and dependency setup

- **MainActivity.kt** enables edge-to-edge drawing, applies the theme, and opens ShopApp.
- **app/AppContainer.kt** creates the repository implementations. ViewModels depend on interfaces, not mock classes.
- **app/AppViewModel.kt** retains the container across Activity recreation, including screen rotation. It does not contain screen business logic.
- All mock repositories receive the same MockStore. Creating a separate store for each repository would break data synchronization.

The container currently belongs to the Activity's retained ViewModel. Data resets after the process ends or that retained owner is cleared. This is not persistent storage.

## Shared application models

**core/model/** contains the data used by the application, rather than backend-specific JSON classes.

- Product: catalog information, shop/category IDs, display names, and variants.
- Variant (in ProductVariant.kt): variant ID, label, price, and original stock.
- Shop and Category: stable IDs and names; Category supports a parent ID.
- CartItem: selected product, variant, and quantity.
- Order and OrderItem: shop ID and item IDs plus snapshots of product name, variant label, unit price, quantity, and delivery address.
- Profile (in UserProfile.kt): editable customer information.
- AccountState: profile, demo sign-in status, and selected demo role.
- ManagementState: the demo account-lock and shop-approval flags.

Prices use Long values in Vietnamese dong. Never use a display name as a database key.
The prototype keeps Vietnamese order-status strings for compatibility. Agree on backend status codes and map them to UI labels when defining the API.

**core/util/CurrencyFormatter.kt** formats prices for Vietnamese display.

## Data layer

### Repository interfaces

**data/repository/** defines what the UI layer can observe and request:

| Interface | Responsibility |
| --- | --- |
| ProductRepository | Observe products and stock usage; refresh the catalog |
| CartRepository | Observe cart items; add, change quantity, and remove |
| OrderRepository | Observe orders; checkout, cancel, and confirm |
| AccountRepository | Observe account/profile; demo login/logout, edit profile, select role |
| ManagementRepository | Observe and update the admin demo flags |

Read-only StateFlow properties expose the current data and subsequent updates.
Suspend functions represent actions that can later involve network or disk work.
Implementations must be safe to call from the main thread.

### Mock implementations

**data/mock/MockData.kt** supplies the sample catalog, shops, categories, and completed order.

**data/mock/MockStore.kt** owns the mutable in-memory data. Only the mock data layer accesses it directly.

The MockProductRepository, MockCartRepository, MockOrderRepository,
MockAccountRepository, and MockManagementRepository implement the corresponding interfaces.

Checkout groups cart items by shop ID, snapshots price/address information, reduces available stock, creates orders, and clears the cart.
Cancellation restores stock only for eligible orders and cannot restore the same order twice.
The mock operations do not suspend internally; their in-memory changes run sequentially in the app's main-thread action coroutines.
A real backend must implement checkout, stock updates, cancellation, and authorization atomically on the server.

## UI layer

### Navigation

- **ui/navigation/ShopApp.kt** connects ViewModels, observes their state with lifecycle awareness, and declares the navigation graph.
- **AppDestination.kt** holds route constants and the five bottom-navigation destinations.
- **SellerNavigation.kt** and **AdminNavigation.kt** declare the Seller (`seller`) and Admin (`admin`) screens; ShopApp calls `sellerGraph` and `adminGraph`. Those screens create their own ViewModels and show progress/errors with `ui/common/ActionFeedback`.
- **BottomNavigationBar.kt** displays the tabs and cart quantity badge.

Navigation is kept outside the screen composables. Screens receive data and event callbacks.

### Features

| Package | Contents and responsibility |
| --- | --- |
| catalog | Shared CatalogScreen and CatalogViewModel for Home, Category, and Search |
| productdetail | Product details, variant selection, add-to-cart feedback |
| cart | CartScreen and CartViewModel; cart actions and checkout |
| orders | Order list/detail screens and OrdersViewModel; cancellation |
| auth | Shared login/register demo form |
| profile | AccountScreen, ProfileScreen, ChangePasswordScreen, and AccountViewModel |
| address | Address book: list, add, edit, delete, set default |
| shop | Public shop page with the shop's active products |
| seller | Shop registration, dashboard, products and variants, order processing, shop vouchers, stats (routes in SellerNavigation.kt) |
| admin | Users, shops, category tree and commission, platform vouchers, carriers, reports (routes in AdminNavigation.kt) |

Home, Category, and Search intentionally share catalog code because their product presentation and filtering are currently the same.
Authentication and profile screens share AccountViewModel. Seller and Admin use ManagementViewModel.
A separate ViewModel for every small screen is not required.

**ui/common/ActionViewModel.kt** provides a small shared action runner:
it launches suspend operations in viewModelScope, reports loading/errors, and preserves coroutine cancellation.
ShopApp shows progress and errors. Success callbacks navigate only after an operation succeeds.
Local text-field values, selected variants, filters, and confirmation dialogs remain small Compose UI state.

**ui/components/** contains Artwork, ProductCard, EmptyState, and shared spacing.
**ui/theme/** defines the common Material color scheme and typography.
Product images are real photos in res/drawable-nodpi, shown by Artwork with painterResource. Sources and licenses: docs/IMAGE_CREDITS.md.

## Resources and Gradle

- **res/** contains strings, Android XML theme resources, launcher assets, and backup configuration.
- **AndroidManifest.xml** declares the launcher Activity and application configuration.
- **keepRules/** contains the existing optimizer rules.
- **app/build.gradle.kts** configures the Android app and its dependencies.
- **gradle/libs.versions.toml** holds the existing dependency version catalog.
- **gradle/wrapper/** and the wrapper scripts provide the project's Gradle version.
- **local.properties** is machine-specific SDK configuration; do not share it as application configuration.

This refactor does not require upgrading AGP, SDK versions, or adding a networking/database framework.

## How to add the backend later

The server and its database should be developed as a separate backend project.
Android should call an API instead of connecting directly to the server database.

When the API contract is agreed, add these packages as actual implementation is needed:

```text
data/remote/
├── api/          # Retrofit service interfaces and HTTP configuration
├── dto/          # Request/response classes matching JSON
├── mapper/       # Convert DTOs to application models
└── repository/   # API-backed implementations of the existing interfaces
```

1. Agree on IDs, pagination, money units, error responses, authentication, and order-status codes.
2. Implement API repositories behind the current interfaces.
3. Map network DTOs to core models; do not expose Retrofit responses to composables.
4. Update observable repository data after successful mutations so all screens remain synchronized.
5. Replace the mock wiring in AppContainer.
6. Re-run behavior tests and add API contract/integration tests.

The existing login signature deliberately accepts only a demo name/email.
Real authentication will require an explicit credential/session contract, token handling, and revised auth ViewModel logic.
Admin role switching and approval flags are demonstration features, not production permissions.
The backend must derive and enforce permissions from the authenticated session.

There is no remote or local package yet because neither has an implementation.
If offline caching is later required, introduce data/local/ for Room or DataStore.
Do not add empty layers, a use-case class for every action, or extra Gradle modules without a concrete need.

## Backend

The REST API lives in `backend/` (Node.js + Express + PostgreSQL, using `docs/database/schema.sql`). See `backend/README.md` and `backend/openapi.yaml`. The app calls it when `api.baseUrl` is set in `local.properties` (see README): `AppContainer` then builds the `data/remote/**` repositories (Retrofit + kotlinx.serialization, `ApiClient`, `Session` for the JWT) instead of the mocks. Unit tests and an empty `api.baseUrl` keep using the mocks.

## Tests and running

- **src/test/** contains local JVM tests. ShopViewModelTest retains its historical filename but now verifies the extracted repository behavior: cart merging, stock limits, variants, checkout splitting, cancellation, snapshots, Seller confirmation, and account/Admin demo actions.
- **src/androidTest/** contains the existing device test. It is not a full UI regression suite.

From the project root on Windows:

```powershell
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug --console=plain
```

In Android Studio, sync Gradle, start an emulator or connect a device (API 24+), select app, and press Run.

Manual regression checklist:
- Open all five tabs and return with Back.
- Search/filter products, open details, switch variants, and add items.
- Change quantities, remove items, and place a multi-shop demo order.
- Open order details, cancel an eligible order, and check restored stock.
- Register/log in with valid demo input, edit a profile, and log out.
- Switch to Seller and confirm a pending Mộc Studio order.
- Switch to Admin and toggle account lock and shop approval.
- Rotate the device and check shared cart/order/profile data remains available.

## Course references and coding style

The refactor follows the course reference materials (not stored in this repository):
- Lessons 1–3: named variables, functions, classes/interfaces, data classes, copy(), collections, and null safety.
- Lessons 5–6: state-driven composables, lists, reusable UI, and Material styling.
- Lesson 7: separation of concerns, ViewModel, single source of truth, and navigation.
- Lesson 8: suspend functions, coroutines, and the repository boundary.
- Lesson 9: observable data with Flow; persistence is intentionally not implemented yet.

Use descriptive variable names and ordinary if/else blocks for business rules.
Use named constructor arguments when several fields have the same type.
Short comments explain why data is copied or shared, rather than commenting every Kotlin keyword.
