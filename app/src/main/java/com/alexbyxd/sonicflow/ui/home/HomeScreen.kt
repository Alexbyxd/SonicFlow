package com.alexbyxd.sonicflow.ui.home

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.alexbyxd.sonicflow.MainActivity
import com.alexbyxd.sonicflow.ui.library.scanLocalFiles
import com.alexbyxd.sonicflow.ui.theme.findActivity
import com.alexbyxd.sonicflow.viewmodel.PlayerSharedViewModel

/**
 * Inicio tab: the full listening recap (S30), now the app's main view.
 */
@Composable
fun HomeScreen(
    viewModel: PlayerSharedViewModel,
    onOpenLibrary: () -> Unit = {}
) {
    val context = LocalContext.current
    val mainActivity = remember(context) { context.findActivity() as? MainActivity }
    val localSongs by viewModel.localSongs.collectAsStateWithLifecycle(emptyList())

    val nestedScrollConnection = remember(mainActivity) {
        val scrollGate = BottomNavScrollGate()
        object : NestedScrollConnection {
            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                mainActivity?.let { activity ->
                    when (scrollGate.onScroll(consumed.y)) {
                        BottomNavScrollAction.HIDE -> activity.hideBottomNavWithAnimation()
                        BottomNavScrollAction.SHOW -> activity.showBottomNavWithAnimation()
                        null -> Unit
                    }
                }
                return super.onPostScroll(consumed, available, source)
            }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.refreshFavorites()
        if (localSongs.isEmpty()) scanLocalFiles(context, viewModel)
    }

    Scaffold(containerColor = MaterialTheme.colorScheme.background) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            HomeRecapContent(
                nestedScrollConnection = nestedScrollConnection,
                viewModel = viewModel,
                onOpenLibrary = onOpenLibrary
            )
        }
    }
}
