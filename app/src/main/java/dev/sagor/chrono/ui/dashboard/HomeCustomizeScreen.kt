package dev.sagor.chrono.ui.dashboard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.sagor.chrono.domain.model.HomeCustomization
import dev.sagor.chrono.domain.model.HomeSectionId
import dev.sagor.chrono.domain.repository.CalendarRepository
import dev.sagor.chrono.ui.components.GlassCard
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class HomeCustomizeViewModel @Inject constructor(
    private val repository: CalendarRepository
) : ViewModel() {

    val customization: StateFlow<HomeCustomization> = repository.homeCustomization
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = HomeCustomization.DEFAULT
        )

    fun toggle(id: HomeSectionId, enabled: Boolean) {
        viewModelScope.launch {
            repository.updateHomeCustomization { it.toggle(id, enabled) }
        }
    }

    fun moveUp(id: HomeSectionId) {
        viewModelScope.launch {
            repository.updateHomeCustomization { it.moveUp(id) }
        }
    }

    fun moveDown(id: HomeSectionId) {
        viewModelScope.launch {
            repository.updateHomeCustomization { it.moveDown(id) }
        }
    }

    fun resetToDefault() {
        viewModelScope.launch {
            repository.resetHomeCustomization()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeCustomizeScreen(
    onBack: () -> Unit,
    viewModel: HomeCustomizeViewModel = hiltViewModel()
) {
    val state by viewModel.customization.collectAsStateWithLifecycle()

    Scaffold(
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("home_customize_back")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "ফিরে যান"
                        )
                    }
                },
                title = {
                    Text(
                        text = "হোম সাজান",
                        fontWeight = FontWeight.Bold
                    )
                },
                actions = {
                    TextButton(
                        onClick = viewModel::resetToDefault,
                        modifier = Modifier.testTag("home_customize_reset")
                    ) {
                        Text("ডিফল্টে ফিরুন")
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .testTag("home_customize_list"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item(key = "customize_hint") {
                Text(
                    text = "হোম পেজের কার্ডগুলো চালু/বন্ধ করুন এবং ▲/▼ বাটন দিয়ে ক্রম পরিবর্তন করুন। উপরের বার, শুভেচ্ছা ও তারিখ কার্ড স্থির থাকবে।",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 4.dp)
                )
            }

            itemsIndexed(
                items = state.items,
                key = { _, item -> item.id.key }
            ) { index, item ->
                GlassCard(
                    shape = RoundedCornerShape(20.dp),
                    tintColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("customize_row_${item.id.key}")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = item.id.titleBn,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = item.id.subtitleBn,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = { viewModel.moveUp(item.id) },
                            enabled = index > 0,
                            modifier = Modifier.testTag("customize_up_${item.id.key}")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowUp,
                                contentDescription = "উপরে নিন"
                            )
                        }
                        IconButton(
                            onClick = { viewModel.moveDown(item.id) },
                            enabled = index < state.items.lastIndex,
                            modifier = Modifier.testTag("customize_down_${item.id.key}")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = "নিচে নিন"
                            )
                        }
                        Switch(
                            checked = item.enabled,
                            onCheckedChange = { viewModel.toggle(item.id, it) },
                            modifier = Modifier.testTag("customize_switch_${item.id.key}")
                        )
                    }
                }
            }
        }
    }
}
