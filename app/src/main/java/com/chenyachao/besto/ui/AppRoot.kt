package com.chenyachao.besto.ui

import androidx.compose.runtime.Composable
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.chenyachao.besto.viewmodel.DishViewModel

private const val ROUTE_LIST = "list"
private const val ROUTE_DETAIL = "detail/{dishId}"
private const val ROUTE_EDIT = "edit?dishId={dishId}"
private const val ROUTE_SETTINGS = "settings"

@Composable
fun AppRoot(vm: DishViewModel) {
    val nav = rememberNavController()

    NavHost(navController = nav, startDestination = ROUTE_LIST) {
        composable(ROUTE_LIST) {
            ListScreen(
                vm = vm,
                onOpenDish = { id -> nav.navigate("detail/$id") },
                onAdd = { nav.navigate("edit?dishId=0") },
                onSettings = { nav.navigate(ROUTE_SETTINGS) }
            )
        }
        composable(
            route = ROUTE_DETAIL,
            arguments = listOf(navArgument("dishId") { type = NavType.LongType })
        ) { entry ->
            val dishId = entry.arguments?.getLong("dishId") ?: 0L
            DetailScreen(
                vm = vm,
                dishId = dishId,
                onEdit = { id -> nav.navigate("edit?dishId=$id") },
                onBack = { nav.popBackStack() }
            )
        }
        composable(
            route = ROUTE_EDIT,
            arguments = listOf(navArgument("dishId") {
                type = NavType.LongType
                defaultValue = 0L
            })
        ) { entry ->
            val dishId = entry.arguments?.getLong("dishId") ?: 0L
            EditScreen(
                vm = vm,
                dishId = dishId,
                onFinished = { nav.popBackStack() }
            )
        }
        composable(ROUTE_SETTINGS) {
            SettingsScreen(vm = vm, onBack = { nav.popBackStack() })
        }
    }
}
