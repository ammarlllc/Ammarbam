package com.example.ui.screens

import android.content.ContentResolver
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.LruCache
import android.util.Size
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults.SecondaryIndicator
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.Formatters
import com.example.model.InstalledAppInfo
import com.example.model.LocalMediaEntry
import com.example.model.ShareCategory
import com.example.model.ShareableItem
import com.example.ui.components.AppIcons
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.CyberMagenta
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.NeonViolet
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ObsidianCardBorder
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceHigh
import com.example.ui.theme.ObsidianSurfaceHighest
import java.io.File
import java.util.Calendar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private enum class SubFilterSegment(val label: String) {
  MOVIEBOX("MovieBox"),
  RECENT("Recent"),
  FOLDERS("Folders"),
}

// Memory-bounded 2 GB RAM friendly thumbnail cache (max ~60 compact 200px bitmaps)
private object MediaThumbnailCache {
  val cache =
    object : LruCache<String, ImageBitmap>(64) {
      override fun sizeOf(key: String, value: ImageBitmap): Int = 1
    }
}

private val SELECT_TAB_ORDER =
  listOf(
    ShareCategory.FILES,
    ShareCategory.VIDEOS,
    ShareCategory.APPS,
    ShareCategory.PHOTOS,
    ShareCategory.FOLDERS,
  )

@Composable
fun SelectContentScreen(
  selectedCategory: ShareCategory,
  onSelectCategory: (ShareCategory) -> Unit,
  installedApps: List<InstalledAppInfo>,
  appsLoading: Boolean,
  appSearchQuery: String,
  onSearchQueryChange: (String) -> Unit,
  localMedia: List<LocalMediaEntry>,
  localMediaLoading: Boolean,
  hasPublicStorageAccess: Boolean,
  hasMovieBoxSafGrant: Boolean = false,
  movieBoxInitialUri: Uri? = null,
  queuedItems: List<ShareableItem>,
  onToggleApp: (InstalledAppInfo) -> Unit,
  onToggleLocalMedia: (LocalMediaEntry) -> Unit,
  onSetLocalGroupSelected: (List<LocalMediaEntry>, Boolean) -> Unit = { _, _ -> },
  onRefreshLocalMedia: () -> Unit,
  onRequestPublicStorage: () -> Unit,
  onGrantMovieBoxTree: (Uri?) -> Unit = {},
  onInstallLocalApk: (String) -> Unit,
  onAddMediaOrFiles: (List<Uri>, ShareCategory) -> Unit,
  onAddFolder: (Uri?) -> Unit,
  onRemoveQueueItem: (String) -> Unit,
  onClearQueue: () -> Unit,
  onProceedToSendRadar: () -> Unit,
) {
  val context = LocalContext.current

  val videoPicker =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.PickMultipleVisualMedia()
    ) { uris ->
      if (uris.isNotEmpty()) onAddMediaOrFiles(uris, ShareCategory.VIDEOS)
    }

  val photoPicker =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.PickMultipleVisualMedia()
    ) { uris ->
      if (uris.isNotEmpty()) onAddMediaOrFiles(uris, ShareCategory.PHOTOS)
    }

  val folderPicker =
    rememberLauncherForActivityResult(contract = ActivityResultContracts.OpenDocumentTree()) { uri ->
      onAddFolder(uri)
    }

  val movieBoxTreeLauncher =
    rememberLauncherForActivityResult(contract = ActivityResultContracts.OpenDocumentTree()) { uri ->
      onGrantMovieBoxTree(uri)
    }

  val filePicker =
    rememberLauncherForActivityResult(contract = ActivityResultContracts.OpenMultipleDocuments()) { uris ->
      if (uris.isNotEmpty()) onAddMediaOrFiles(uris, ShareCategory.FILES)
    }

  val safVideoPicker =
    rememberLauncherForActivityResult(contract = ActivityResultContracts.OpenMultipleDocuments()) { uris ->
      if (uris.isNotEmpty()) onAddMediaOrFiles(uris, ShareCategory.VIDEOS)
    }

  val safPhotoPicker =
    rememberLauncherForActivityResult(contract = ActivityResultContracts.OpenMultipleDocuments()) { uris ->
      if (uris.isNotEmpty()) onAddMediaOrFiles(uris, ShareCategory.PHOTOS)
    }

  val queuedPackages = remember(queuedItems) { queuedItems.mapNotNull { it.packageName }.toHashSet() }
  val queuedPathsOrUris =
    remember(queuedItems) {
      queuedItems
        .flatMap { listOfNotNull(it.localFilePath, it.uri?.toString()) }
        .toHashSet()
    }
  val totalQueueBytes = remember(queuedItems) { queuedItems.sumOf { it.sizeBytes } }

  var searchExpanded by rememberSaveable { mutableStateOf(false) }
  var subSegment by rememberSaveable { mutableStateOf(SubFilterSegment.RECENT) }
  var selectedFolderTag by rememberSaveable { mutableStateOf("All") }

  val launchMovieBoxPicker = {
    try {
      movieBoxTreeLauncher.launch(movieBoxInitialUri)
    } catch (_: Throwable) {
      try {
        movieBoxTreeLauncher.launch(null)
      } catch (_: Throwable) {
        Toast.makeText(context, "Unable to open folder access", Toast.LENGTH_SHORT).show()
      }
    }
  }

  Column(
    modifier = Modifier.fillMaxSize().background(ObsidianBg),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Column(modifier = Modifier.weight(1f).widthIn(max = 720.dp).fillMaxWidth()) {
      // Screenshot-2 Header Row: "Select Files" + Search Icon
      Row(
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          text = "Select Files",
          style = MaterialTheme.typography.headlineSmall,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
          IconButton(onClick = onRefreshLocalMedia) {
            Icon(
              Icons.Rounded.Refresh,
              contentDescription = "Refresh storage & MovieBox",
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          IconButton(
            onClick = { searchExpanded = !searchExpanded },
            modifier = Modifier.testTag("toggle_search_button"),
          ) {
            Icon(
              imageVector = if (searchExpanded) Icons.Rounded.Close else Icons.Rounded.Search,
              contentDescription = "Search files or apps",
              tint = if (searchExpanded) CyberCyan else MaterialTheme.colorScheme.onSurface,
            )
          }
        }
      }

      if (searchExpanded || selectedCategory == ShareCategory.APPS) {
        OutlinedTextField(
          value = appSearchQuery,
          onValueChange = onSearchQueryChange,
          singleLine = true,
          placeholder = {
            Text(
              if (selectedCategory == ShareCategory.APPS)
                "Search ${installedApps.size} installed apps..."
              else "Search MovieBox, videos, photos & files..."
            )
          },
          leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
          trailingIcon = {
            if (appSearchQuery.isNotEmpty()) {
              IconButton(onClick = { onSearchQueryChange("") }) {
                Icon(Icons.Rounded.Close, contentDescription = "Clear search")
              }
            }
          },
          shape = RoundedCornerShape(14.dp),
          modifier =
            Modifier.fillMaxWidth()
              .padding(horizontal = 16.dp, vertical = 6.dp)
              .testTag("app_search_input"),
        )
      }

      // Horizontal Category Tabs (FILES | VIDEOS | APPS | PHOTOS | FOLDERS)
      val selectedTabIndex = SELECT_TAB_ORDER.indexOf(selectedCategory).coerceAtLeast(0)
      ScrollableTabRow(
        selectedTabIndex = selectedTabIndex,
        containerColor = ObsidianBg,
        contentColor = CyberCyan,
        edgePadding = 12.dp,
        indicator = { tabPositions ->
          if (selectedTabIndex in tabPositions.indices) {
            SecondaryIndicator(
              modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTabIndex]),
              height = 3.dp,
              color = CyberCyan,
            )
          }
        },
        divider = { HorizontalDivider(color = ObsidianCardBorder.copy(alpha = 0.45f)) },
      ) {
        SELECT_TAB_ORDER.forEach { cat ->
          val count = queuedItems.count { it.category == cat }
          val isSelected = cat == selectedCategory
          Tab(
            selected = isSelected,
            onClick = { onSelectCategory(cat) },
            modifier = Modifier.testTag("tab_${cat.name.lowercase()}"),
            text = {
              Text(
                text =
                  if (count > 0) "${cat.label.uppercase()} ($count)"
                  else cat.label.uppercase(),
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                color =
                  if (isSelected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                letterSpacing = 0.4.sp,
              )
            },
          )
        }
      }

      // Screenshot-2 3-Segment Sub-Pill Bar: [ MovieBox | Recent | Folders ]
      if (selectedCategory != ShareCategory.APPS) {
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = ObsidianSurface,
          modifier =
            Modifier.fillMaxWidth()
              .padding(horizontal = 16.dp, vertical = 10.dp)
              .border(1.dp, ObsidianCardBorder.copy(alpha = 0.5f), RoundedCornerShape(14.dp)),
        ) {
          Row(
            modifier = Modifier.padding(4.dp).fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            SubFilterSegment.entries.forEach { seg ->
              val active = subSegment == seg
              Surface(
                shape = RoundedCornerShape(11.dp),
                color = if (active) ObsidianSurfaceHighest else Color.Transparent,
                modifier =
                  Modifier.weight(1f)
                    .clip(RoundedCornerShape(11.dp))
                    .then(
                      if (active)
                        Modifier.border(
                          1.dp,
                          CyberCyan.copy(alpha = 0.55f),
                          RoundedCornerShape(11.dp),
                        )
                      else Modifier
                    )
                    .clickable {
                      subSegment = seg
                      if (seg == SubFilterSegment.MOVIEBOX) selectedFolderTag = "MovieBox"
                    }
                    .testTag("segment_${seg.name.lowercase()}"),
              ) {
                Box(
                  modifier = Modifier.padding(vertical = 9.dp),
                  contentAlignment = Alignment.Center,
                ) {
                  Text(
                    text = seg.label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                    color = if (active) CyberCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
            }
          }
        }
      }

      // Main Tab Body
      Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
        when (selectedCategory) {
          ShareCategory.APPS -> {
            val filtered =
              remember(installedApps, appSearchQuery) {
                if (appSearchQuery.isBlank()) installedApps
                else {
                  val q = appSearchQuery.trim().lowercase()
                  installedApps.filter {
                    it.appName.lowercase().contains(q) || it.packageName.lowercase().contains(q)
                  }
                }
              }

            Column(modifier = Modifier.fillMaxSize()) {
              Surface(
                shape = RoundedCornerShape(12.dp),
                color = ElectricViolet.copy(alpha = 0.14f),
                modifier =
                  Modifier.fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .border(1.dp, ElectricViolet.copy(alpha = 0.4f), RoundedCornerShape(12.dp)),
              ) {
                Text(
                  text =
                    "Includes Base APK + Split APKs + accessible OBB data (Unlimited selection).",
                  style = MaterialTheme.typography.labelSmall,
                  color = CyberCyan,
                  modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                )
              }

              if (appsLoading) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                  CircularProgressIndicator(color = CyberCyan)
                }
              } else {
                LazyColumn(
                  contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 16.dp),
                  verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  items(filtered, key = { it.packageName }) { app ->
                    InstalledAppRow(
                      app = app,
                      selected = queuedPackages.contains(app.packageName),
                      onClick = { onToggleApp(app) },
                    )
                  }
                }
              }
            }
          }

          ShareCategory.VIDEOS -> {
            val videoEntries =
              remember(localMedia, subSegment, appSearchQuery, selectedFolderTag) {
                filterEntriesForTab(
                  all = localMedia,
                  category = ShareCategory.VIDEOS,
                  subSegment = subSegment,
                  folderTag = selectedFolderTag,
                  query = appSearchQuery,
                )
              }

            MediaGridAndMovieBoxView(
              category = ShareCategory.VIDEOS,
              subSegment = subSegment,
              entries = videoEntries,
              allEntries = localMedia,
              queuedInCat = queuedItems.filter { it.category == ShareCategory.VIDEOS },
              localLoading = localMediaLoading,
              hasPublicStorageAccess = hasPublicStorageAccess,
              hasMovieBoxSafGrant = hasMovieBoxSafGrant,
              queuedPathsOrUris = queuedPathsOrUris,
              selectedFolderTag = selectedFolderTag,
              onSelectFolderTag = { selectedFolderTag = it },
              onToggleEntry = onToggleLocalMedia,
              onSetGroupSelected = onSetLocalGroupSelected,
              onRemoveQueueItem = onRemoveQueueItem,
              onRequestPublicStorage = onRequestPublicStorage,
              onUnlockMovieBox = launchMovieBoxPicker,
              onInstallLocalApk = onInstallLocalApk,
              primaryPickerLabel = "Pick Videos (Unlimited)",
              primaryPickerTag = "pick_videos_button",
              onPrimaryPick = {
                try {
                  videoPicker.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                  )
                } catch (_: Throwable) {
                  try {
                    safVideoPicker.launch(arrayOf("video/*"))
                  } catch (_: Throwable) {}
                }
              },
              onPickFolder = {
                try {
                  folderPicker.launch(null)
                } catch (_: Throwable) {}
              },
            )
          }

          ShareCategory.PHOTOS -> {
            val photoEntries =
              remember(localMedia, subSegment, appSearchQuery, selectedFolderTag) {
                filterEntriesForTab(
                  all = localMedia,
                  category = ShareCategory.PHOTOS,
                  subSegment = subSegment,
                  folderTag = selectedFolderTag,
                  query = appSearchQuery,
                )
              }

            MediaGridAndMovieBoxView(
              category = ShareCategory.PHOTOS,
              subSegment = subSegment,
              entries = photoEntries,
              allEntries = localMedia,
              queuedInCat = queuedItems.filter { it.category == ShareCategory.PHOTOS },
              localLoading = localMediaLoading,
              hasPublicStorageAccess = hasPublicStorageAccess,
              hasMovieBoxSafGrant = hasMovieBoxSafGrant,
              queuedPathsOrUris = queuedPathsOrUris,
              selectedFolderTag = selectedFolderTag,
              onSelectFolderTag = { selectedFolderTag = it },
              onToggleEntry = onToggleLocalMedia,
              onSetGroupSelected = onSetLocalGroupSelected,
              onRemoveQueueItem = onRemoveQueueItem,
              onRequestPublicStorage = onRequestPublicStorage,
              onUnlockMovieBox = launchMovieBoxPicker,
              onInstallLocalApk = onInstallLocalApk,
              primaryPickerLabel = "Pick Photos (Unlimited)",
              primaryPickerTag = "pick_photos_button",
              onPrimaryPick = {
                try {
                  photoPicker.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                  )
                } catch (_: Throwable) {
                  try {
                    safPhotoPicker.launch(arrayOf("image/*"))
                  } catch (_: Throwable) {}
                }
              },
              onPickFolder = {
                try {
                  folderPicker.launch(null)
                } catch (_: Throwable) {}
              },
            )
          }

          ShareCategory.FOLDERS -> {
            val folderModeEntries =
              remember(localMedia, subSegment, appSearchQuery, selectedFolderTag) {
                filterEntriesForTab(
                  all = localMedia,
                  category = ShareCategory.FOLDERS,
                  subSegment = subSegment,
                  folderTag = selectedFolderTag,
                  query = appSearchQuery,
                )
              }

            FilesAndFoldersListView(
              category = ShareCategory.FOLDERS,
              subSegment = subSegment,
              entries = folderModeEntries,
              allEntries = localMedia,
              queuedInCat = queuedItems.filter { it.category == ShareCategory.FOLDERS },
              localLoading = localMediaLoading,
              hasPublicStorageAccess = hasPublicStorageAccess,
              hasMovieBoxSafGrant = hasMovieBoxSafGrant,
              queuedPathsOrUris = queuedPathsOrUris,
              selectedFolderTag = selectedFolderTag,
              onSelectFolderTag = { selectedFolderTag = it },
              onToggleEntry = onToggleLocalMedia,
              onRemoveQueueItem = onRemoveQueueItem,
              onRequestPublicStorage = onRequestPublicStorage,
              onUnlockMovieBox = launchMovieBoxPicker,
              onInstallLocalApk = onInstallLocalApk,
              primaryActionLabel = "Pick Entire Folder (SAF Tree)",
              primaryActionTag = "pick_folder_button",
              onPrimaryAction = {
                try {
                  folderPicker.launch(null)
                } catch (_: Throwable) {}
              },
            )
          }

          ShareCategory.FILES -> {
            val fileEntries =
              remember(localMedia, subSegment, appSearchQuery, selectedFolderTag) {
                filterEntriesForTab(
                  all = localMedia,
                  category = ShareCategory.FILES,
                  subSegment = subSegment,
                  folderTag = selectedFolderTag,
                  query = appSearchQuery,
                )
              }

            FilesAndFoldersListView(
              category = ShareCategory.FILES,
              subSegment = subSegment,
              entries = fileEntries,
              allEntries = localMedia,
              queuedInCat = queuedItems.filter { it.category == ShareCategory.FILES },
              localLoading = localMediaLoading,
              hasPublicStorageAccess = hasPublicStorageAccess,
              hasMovieBoxSafGrant = hasMovieBoxSafGrant,
              queuedPathsOrUris = queuedPathsOrUris,
              selectedFolderTag = selectedFolderTag,
              onSelectFolderTag = { selectedFolderTag = it },
              onToggleEntry = onToggleLocalMedia,
              onRemoveQueueItem = onRemoveQueueItem,
              onRequestPublicStorage = onRequestPublicStorage,
              onUnlockMovieBox = launchMovieBoxPicker,
              onInstallLocalApk = onInstallLocalApk,
              primaryActionLabel = "Pick Any Files (Unlimited)",
              primaryActionTag = "pick_files_button",
              onPrimaryAction = {
                try {
                  filePicker.launch(arrayOf("*/*"))
                } catch (_: Throwable) {}
              },
            )
          }
        }
      }
    }

    // Screenshot-2 Bottom Sticky Bar: "X file(s) selected" + NEXT button
    Surface(
      color = ObsidianSurfaceHigh,
      tonalElevation = 10.dp,
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column {
        HorizontalDivider(color = ObsidianCardBorder.copy(alpha = 0.7f))
        Row(
          modifier =
            Modifier.widthIn(max = 720.dp)
              .fillMaxWidth()
              .align(Alignment.CenterHorizontally)
              .padding(horizontal = 16.dp, vertical = 10.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Text(
                text = "${queuedItems.size} file(s) selected",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
              )
              if (queuedItems.isNotEmpty()) {
                TextButton(
                  onClick = onClearQueue,
                  modifier = Modifier.padding(start = 4.dp).testTag("clear_queue_button"),
                  contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                ) {
                  Text("Clear", style = MaterialTheme.typography.labelSmall, color = CyberCyan)
                }
              }
            }
            if (queuedItems.isNotEmpty()) {
              Text(
                text = Formatters.formatBytes(totalQueueBytes),
                style = MaterialTheme.typography.labelSmall,
                color = CyberCyan,
                fontFamily = JetBrainsMonoFamily,
              )
            }
          }

          Button(
            onClick = {
              if (queuedItems.isEmpty()) {
                Toast.makeText(context, "Select at least 1 item to send", Toast.LENGTH_SHORT).show()
              } else {
                onProceedToSendRadar()
              }
            },
            colors =
              ButtonDefaults.buttonColors(
                containerColor = if (queuedItems.isNotEmpty()) ElectricViolet else ObsidianSurface,
                contentColor =
                  if (queuedItems.isNotEmpty()) Color.White
                  else MaterialTheme.colorScheme.onSurfaceVariant,
              ),
            shape = RoundedCornerShape(14.dp),
            modifier =
              Modifier.widthIn(min = 136.dp)
                .height(48.dp)
                .testTag("send_now_queue_button"),
          ) {
            Text("NEXT", fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp)
          }
        }
      }
    }
  }
}

private fun filterEntriesForTab(
  all: List<LocalMediaEntry>,
  category: ShareCategory,
  subSegment: SubFilterSegment,
  folderTag: String,
  query: String,
): List<LocalMediaEntry> {
  val base =
    when (subSegment) {
      SubFilterSegment.MOVIEBOX ->
        all.filter { it.sourceTag == "MovieBox" || it.sourceTag == "MovieBox Transfer" }
      SubFilterSegment.FOLDERS -> {
        if (folderTag == "All") all
        else all.filter { it.sourceTag == folderTag }
      }
      SubFilterSegment.RECENT -> {
        when (category) {
          ShareCategory.VIDEOS -> all.filter { it.category == ShareCategory.VIDEOS }
          ShareCategory.PHOTOS -> all.filter { it.category == ShareCategory.PHOTOS }
          else -> all
        }
      }
    }
  if (query.isBlank()) return base
  val q = query.trim().lowercase()
  return base.filter {
    it.displayName.lowercase().contains(q) || it.sourceTag.lowercase().contains(q)
  }
}

@Composable
private fun MediaGridAndMovieBoxView(
  category: ShareCategory,
  subSegment: SubFilterSegment,
  entries: List<LocalMediaEntry>,
  allEntries: List<LocalMediaEntry>,
  queuedInCat: List<ShareableItem>,
  localLoading: Boolean,
  hasPublicStorageAccess: Boolean,
  hasMovieBoxSafGrant: Boolean,
  queuedPathsOrUris: HashSet<String>,
  selectedFolderTag: String,
  onSelectFolderTag: (String) -> Unit,
  onToggleEntry: (LocalMediaEntry) -> Unit,
  onSetGroupSelected: (List<LocalMediaEntry>, Boolean) -> Unit,
  onRemoveQueueItem: (String) -> Unit,
  onRequestPublicStorage: () -> Unit,
  onUnlockMovieBox: () -> Unit,
  onInstallLocalApk: (String) -> Unit,
  primaryPickerLabel: String,
  primaryPickerTag: String,
  onPrimaryPick: () -> Unit,
  onPickFolder: () -> Unit,
) {
  val isEntrySelected: (LocalMediaEntry) -> Boolean = { entry ->
    queuedPathsOrUris.contains(entry.filePath) ||
      (entry.contentUriString != null && queuedPathsOrUris.contains(entry.contentUriString))
  }

  val startOfToday = remember {
    Calendar.getInstance()
      .apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
      }
      .timeInMillis
  }

  val todayList = remember(entries) { entries.filter { it.modifiedMs >= startOfToday } }
  val earlierList = remember(entries) { entries.filter { it.modifiedMs < startOfToday } }
  var todayExpanded by rememberSaveable { mutableStateOf(true) }
  var earlierExpanded by rememberSaveable { mutableStateOf(true) }

  LazyVerticalGrid(
    columns = GridCells.Adaptive(minSize = 104.dp),
    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 2.dp, bottom = 16.dp),
    verticalArrangement = Arrangement.spacedBy(4.dp),
    horizontalArrangement = Arrangement.spacedBy(4.dp),
  ) {
    // MovieBox SAF / Storage Unlock Banner when scanning MovieBox or permissions missing
    if (subSegment == SubFilterSegment.MOVIEBOX && !hasMovieBoxSafGrant) {
      item(span = { GridItemSpan(maxLineSpan) }) {
        MovieBoxAccessCard(
          hasPublicStorageAccess = hasPublicStorageAccess,
          hasMovieBoxSafGrant = hasMovieBoxSafGrant,
          onUnlockMovieBox = onUnlockMovieBox,
          onRequestPublicStorage = onRequestPublicStorage,
        )
      }
    }

    if (subSegment == SubFilterSegment.FOLDERS) {
      item(span = { GridItemSpan(maxLineSpan) }) {
        FolderShortcutChipsRow(
          allEntries = allEntries,
          selectedTag = selectedFolderTag,
          onSelectTag = onSelectFolderTag,
          onPickFolder = onPickFolder,
        )
      }
    }

    // Quick Pick Action Row + Queued Picked Items summary
    item(span = { GridItemSpan(maxLineSpan) }) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        OutlinedButton(
          onClick = onPrimaryPick,
          shape = RoundedCornerShape(12.dp),
          modifier =
            Modifier.weight(1f).minimumInteractiveComponentSize().testTag(primaryPickerTag),
        ) {
          Icon(
            imageVector =
              if (category == ShareCategory.VIDEOS) AppIcons.VideoLibrary else AppIcons.PhotoLibrary,
            contentDescription = null,
            tint = CyberCyan,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(primaryPickerLabel, color = CyberCyan, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (subSegment != SubFilterSegment.MOVIEBOX && !hasPublicStorageAccess) {
          OutlinedButton(
            onClick = onRequestPublicStorage,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.minimumInteractiveComponentSize(),
          ) {
            Text("All Files", color = AmberWarning)
          }
        }
      }
    }

    if (queuedInCat.any { it.localFilePath == null }) {
      item(span = { GridItemSpan(maxLineSpan) }) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(bottom = 8.dp)) {
          queuedInCat
            .filter { it.localFilePath == null }
            .forEach { item ->
              QueuedUriRow(item = item, onRemove = { onRemoveQueueItem(item.id) })
            }
        }
      }
    }

    if (localLoading && entries.isEmpty()) {
      item(span = { GridItemSpan(maxLineSpan) }) {
        Box(
          modifier = Modifier.fillMaxWidth().padding(32.dp),
          contentAlignment = Alignment.Center,
        ) {
          CircularProgressIndicator(color = CyberCyan)
        }
      }
    } else if (entries.isEmpty()) {
      item(span = { GridItemSpan(maxLineSpan) }) {
        EmptyMediaStateCard(
          subSegment = subSegment,
          onUnlockMovieBox = onUnlockMovieBox,
          onPrimaryPick = onPrimaryPick,
        )
      }
    } else {
      if (todayList.isNotEmpty()) {
        val allTodaySelected = todayList.all(isEntrySelected)
        item(span = { GridItemSpan(maxLineSpan) }) {
          MediaSectionHeader(
            title = "Today (${todayList.size})",
            expanded = todayExpanded,
            allSelected = allTodaySelected,
            onToggleExpand = { todayExpanded = !todayExpanded },
            onToggleSelectAll = { onSetGroupSelected(todayList, !allTodaySelected) },
          )
        }
        if (todayExpanded) {
          items(todayList, key = { it.id }) { entry ->
            MediaThumbnailTile(
              entry = entry,
              selected = isEntrySelected(entry),
              onClick = { onToggleEntry(entry) },
            )
          }
        }
      }

      if (earlierList.isNotEmpty()) {
        val label =
          if (subSegment == SubFilterSegment.MOVIEBOX) "MovieBox & Transfers (${earlierList.size})"
          else "Earlier (${earlierList.size})"
        val allEarlierSelected = earlierList.all(isEntrySelected)
        item(span = { GridItemSpan(maxLineSpan) }) {
          MediaSectionHeader(
            title = label,
            expanded = earlierExpanded,
            allSelected = allEarlierSelected,
            onToggleExpand = { earlierExpanded = !earlierExpanded },
            onToggleSelectAll = { onSetGroupSelected(earlierList, !allEarlierSelected) },
          )
        }
        if (earlierExpanded) {
          items(earlierList, key = { it.id }) { entry ->
            MediaThumbnailTile(
              entry = entry,
              selected = isEntrySelected(entry),
              onClick = { onToggleEntry(entry) },
            )
          }
        }
      }
    }
  }
}

@Composable
private fun MediaSectionHeader(
  title: String,
  expanded: Boolean,
  allSelected: Boolean,
  onToggleExpand: () -> Unit,
  onToggleSelectAll: () -> Unit,
) {
  Row(
    modifier =
      Modifier.fillMaxWidth()
        .padding(vertical = 4.dp)
        .clickable(onClick = onToggleExpand)
        .minimumInteractiveComponentSize(),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      Icon(
        imageVector =
          if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Spacer(modifier = Modifier.width(6.dp))
      Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurface,
      )
    }
    IconButton(onClick = onToggleSelectAll) {
      Icon(
        imageVector =
          if (allSelected) Icons.Rounded.CheckCircle else AppIcons.RadioButtonUnchecked,
        contentDescription = "Select all in $title",
        tint = if (allSelected) CyberCyan else MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

@Composable
private fun MediaThumbnailTile(
  entry: LocalMediaEntry,
  selected: Boolean,
  onClick: () -> Unit,
) {
  val context = LocalContext.current
  val cacheKey = entry.contentUriString ?: entry.filePath
  val thumb by
    produceState<ImageBitmap?>(initialValue = MediaThumbnailCache.cache.get(cacheKey), cacheKey) {
      if (value != null) return@produceState
      val loaded =
        withContext(Dispatchers.IO) {
          loadCompactMediaThumbnail(context, entry)
        }
      if (loaded != null) {
        MediaThumbnailCache.cache.put(cacheKey, loaded)
        value = loaded
      }
    }

  Box(
    modifier =
      Modifier.aspectRatio(1f)
        .clip(RoundedCornerShape(8.dp))
        .background(ObsidianSurfaceHigh)
        .then(
          if (selected) Modifier.border(2.dp, CyberCyan, RoundedCornerShape(8.dp))
          else Modifier.border(0.5.dp, ObsidianCardBorder.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
        )
        .clickable(onClick = onClick)
        .testTag("media_tile_${entry.id}"),
  ) {
    if (thumb != null) {
      Image(
        bitmap = thumb!!,
        contentDescription = entry.displayName,
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize(),
      )
    } else {
      Box(
        modifier = Modifier.fillMaxSize().background(ObsidianSurface),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector =
            when {
              entry.sourceTag.startsWith("MovieBox") -> AppIcons.Movie
              entry.category == ShareCategory.VIDEOS -> AppIcons.VideoLibrary
              entry.category == ShareCategory.PHOTOS -> AppIcons.PhotoLibrary
              else -> AppIcons.InsertDriveFile
            },
          contentDescription = entry.displayName,
          tint = if (entry.sourceTag.startsWith("MovieBox")) CyberMagenta else CyberCyan,
          modifier = Modifier.size(30.dp),
        )
      }
    }

    // Subtle dark gradient at bottom for readability of duration / source label
    Box(
      modifier =
        Modifier.fillMaxWidth()
          .height(34.dp)
          .align(Alignment.BottomCenter)
          .background(
            Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f)))
          )
    )

    // Source badge on top-left when from MovieBox / Transfer / Ammarshare
    if (entry.sourceTag.startsWith("MovieBox") || entry.sourceTag == "Ammarshare") {
      Surface(
        shape = RoundedCornerShape(6.dp),
        color =
          if (entry.sourceTag == "MovieBox Transfer") ElectricViolet.copy(alpha = 0.88f)
          else if (entry.sourceTag == "MovieBox") CyberMagenta.copy(alpha = 0.88f)
          else EmeraldSuccess.copy(alpha = 0.88f),
        modifier = Modifier.align(Alignment.TopStart).padding(5.dp),
      ) {
        Text(
          text =
            when (entry.sourceTag) {
              "MovieBox Transfer" -> "MB Transfer"
              "MovieBox" -> "MovieBox"
              else -> "Ammar"
            },
          style = MaterialTheme.typography.labelSmall,
          fontSize = 9.sp,
          color = Color.White,
          fontWeight = FontWeight.Bold,
          modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
        )
      }
    }

    // Screenshot-2 Top-Right Selection Circle
    Box(
      modifier =
        Modifier.align(Alignment.TopEnd)
          .padding(5.dp)
          .size(22.dp)
          .clip(CircleShape)
          .background(if (selected) ObsidianBg else Color.Black.copy(alpha = 0.45f)),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        imageVector =
          if (selected) Icons.Rounded.CheckCircle else AppIcons.RadioButtonUnchecked,
        contentDescription = if (selected) "Selected" else "Select ${entry.displayName}",
        tint = if (selected) CyberCyan else Color.White.copy(alpha = 0.9f),
        modifier = Modifier.size(20.dp),
      )
    }

    // Screenshot-2 Bottom-Right Duration / Size Pill
    val badgeText =
      if (entry.durationMs > 0L) Formatters.formatDuration(entry.durationMs)
      else Formatters.formatBytes(entry.sizeBytes)
    Text(
      text = badgeText,
      style = MaterialTheme.typography.labelSmall,
      fontFamily = JetBrainsMonoFamily,
      fontSize = 11.sp,
      fontWeight = FontWeight.SemiBold,
      color = Color.White,
      modifier = Modifier.align(Alignment.BottomEnd).padding(horizontal = 6.dp, vertical = 4.dp),
    )

    if (thumb == null) {
      Text(
        text = entry.displayName,
        style = MaterialTheme.typography.labelSmall,
        fontSize = 10.sp,
        color = Color.White.copy(alpha = 0.9f),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.align(Alignment.BottomStart).padding(start = 6.dp, end = 48.dp, bottom = 4.dp),
      )
    }
  }
}

@Composable
private fun FilesAndFoldersListView(
  category: ShareCategory,
  subSegment: SubFilterSegment,
  entries: List<LocalMediaEntry>,
  allEntries: List<LocalMediaEntry>,
  queuedInCat: List<ShareableItem>,
  localLoading: Boolean,
  hasPublicStorageAccess: Boolean,
  hasMovieBoxSafGrant: Boolean,
  queuedPathsOrUris: HashSet<String>,
  selectedFolderTag: String,
  onSelectFolderTag: (String) -> Unit,
  onToggleEntry: (LocalMediaEntry) -> Unit,
  onRemoveQueueItem: (String) -> Unit,
  onRequestPublicStorage: () -> Unit,
  onUnlockMovieBox: () -> Unit,
  onInstallLocalApk: (String) -> Unit,
  primaryActionLabel: String,
  primaryActionTag: String,
  onPrimaryAction: () -> Unit,
) {
  LazyColumn(
    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 16.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    item {
      Button(
        onClick = onPrimaryAction,
        colors =
          ButtonDefaults.buttonColors(
            containerColor = ElectricViolet,
            contentColor = Color.White,
          ),
        shape = RoundedCornerShape(14.dp),
        modifier =
          Modifier.fillMaxWidth()
            .minimumInteractiveComponentSize()
            .testTag(primaryActionTag),
      ) {
        Icon(
          if (category == ShareCategory.FOLDERS) AppIcons.CreateNewFolder else AppIcons.InsertDriveFile,
          contentDescription = null,
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(primaryActionLabel, fontWeight = FontWeight.Bold)
      }
    }

    if (subSegment == SubFilterSegment.MOVIEBOX || !hasMovieBoxSafGrant) {
      item {
        MovieBoxAccessCard(
          hasPublicStorageAccess = hasPublicStorageAccess,
          hasMovieBoxSafGrant = hasMovieBoxSafGrant,
          onUnlockMovieBox = onUnlockMovieBox,
          onRequestPublicStorage = onRequestPublicStorage,
        )
      }
    }

    if (subSegment == SubFilterSegment.FOLDERS) {
      item {
        FolderShortcutChipsRow(
          allEntries = allEntries,
          selectedTag = selectedFolderTag,
          onSelectTag = onSelectFolderTag,
          onPickFolder = onPrimaryAction,
        )
      }
    }

    if (queuedInCat.isNotEmpty()) {
      item {
        Text(
          text = "Queued in ${category.label} (${queuedInCat.size})",
          style = MaterialTheme.typography.titleSmall,
          color = CyberCyan,
        )
      }
      items(queuedInCat, key = { it.id }) { item ->
        QueuedUriRow(item = item, onRemove = { onRemoveQueueItem(item.id) })
      }
    }

    if (localLoading && entries.isEmpty()) {
      item {
        Box(modifier = Modifier.fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) {
          CircularProgressIndicator(color = CyberCyan)
        }
      }
    } else if (entries.isEmpty()) {
      item {
        EmptyMediaStateCard(
          subSegment = subSegment,
          onUnlockMovieBox = onUnlockMovieBox,
          onPrimaryPick = onPrimaryAction,
        )
      }
    } else {
      items(entries, key = { it.id }) { entry ->
        val isQueued =
          queuedPathsOrUris.contains(entry.filePath) ||
            (entry.contentUriString != null && queuedPathsOrUris.contains(entry.contentUriString))
        val isApk = entry.displayName.endsWith(".apk", ignoreCase = true)

        Surface(
          shape = RoundedCornerShape(14.dp),
          color = if (isQueued) ElectricViolet.copy(alpha = 0.2f) else ObsidianSurfaceHigh,
          modifier =
            Modifier.fillMaxWidth()
              .clip(RoundedCornerShape(14.dp))
              .border(
                1.dp,
                if (isQueued) CyberCyan else ObsidianCardBorder.copy(alpha = 0.7f),
                RoundedCornerShape(14.dp),
              )
              .clickable { onToggleEntry(entry) }
              .minimumInteractiveComponentSize(),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Box(
              modifier =
                Modifier.size(40.dp)
                  .clip(RoundedCornerShape(10.dp))
                  .background(
                    when {
                      entry.sourceTag.startsWith("MovieBox") -> CyberMagenta.copy(alpha = 0.22f)
                      else -> CyberCyan.copy(alpha = 0.16f)
                    }
                  ),
              contentAlignment = Alignment.Center,
            ) {
              Icon(
                imageVector =
                  when {
                    entry.sourceTag.startsWith("MovieBox") -> AppIcons.Movie
                    isApk -> AppIcons.Apps
                    entry.category == ShareCategory.VIDEOS -> AppIcons.VideoLibrary
                    else -> AppIcons.InsertDriveFile
                  },
                contentDescription = null,
                tint = if (entry.sourceTag.startsWith("MovieBox")) CyberMagenta else CyberCyan,
              )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = entry.displayName,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text = "${entry.sourceTag} • ${Formatters.formatBytes(entry.sizeBytes)}",
                style = MaterialTheme.typography.labelSmall,
                fontFamily = JetBrainsMonoFamily,
                color =
                  if (entry.sourceTag == "Ammarshare") EmeraldSuccess
                  else if (entry.sourceTag == "MovieBox Transfer") CyberCyan
                  else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
              )
            }
            if (isApk) {
              TextButton(onClick = { onInstallLocalApk(entry.filePath) }) {
                Text("Install", color = EmeraldSuccess, fontWeight = FontWeight.Bold)
              }
            }
            Icon(
              imageVector =
                if (isQueued) Icons.Rounded.CheckCircle else AppIcons.RadioButtonUnchecked,
              contentDescription = if (isQueued) "Queued" else "Tap to queue",
              tint = if (isQueued) CyberCyan else MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun MovieBoxAccessCard(
  hasPublicStorageAccess: Boolean,
  hasMovieBoxSafGrant: Boolean,
  onUnlockMovieBox: () -> Unit,
  onRequestPublicStorage: () -> Unit,
) {
  Surface(
    shape = RoundedCornerShape(16.dp),
    color = ElectricViolet.copy(alpha = 0.12f),
    modifier =
      Modifier.fillMaxWidth()
        .padding(bottom = 8.dp)
        .border(1.dp, ElectricViolet.copy(alpha = 0.45f), RoundedCornerShape(16.dp)),
  ) {
    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Text(
        text = "MovieBox (com.community.oneroom) Download/d & transfer",
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
        color = CyberCyan,
      )
      Text(
        text =
          "Android 11+ protects /Android/data. Tap below to grant folder access to Download/d & transfer directly inside Fast Share.",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(
          onClick = onUnlockMovieBox,
          colors = ButtonDefaults.buttonColors(containerColor = CyberCyan, contentColor = ObsidianBg),
          shape = RoundedCornerShape(10.dp),
          modifier = Modifier.weight(1f).minimumInteractiveComponentSize(),
        ) {
          Text(
            if (hasMovieBoxSafGrant) "Re-link MovieBox" else "Unlock MovieBox Folder",
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        if (!hasPublicStorageAccess) {
          OutlinedButton(
            onClick = onRequestPublicStorage,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.minimumInteractiveComponentSize(),
          ) {
            Text("All Files", color = AmberWarning)
          }
        }
      }
    }
  }
}

@Composable
private fun FolderShortcutChipsRow(
  allEntries: List<LocalMediaEntry>,
  selectedTag: String,
  onSelectTag: (String) -> Unit,
  onPickFolder: () -> Unit,
) {
  val tags = listOf("All", "MovieBox", "MovieBox Transfer", "Ammarshare", "Downloads", "Movies")
  Column(modifier = Modifier.padding(bottom = 6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      tags.take(3).forEach { tag ->
        val count = if (tag == "All") allEntries.size else allEntries.count { it.sourceTag == tag }
        FolderChip(
          label = if (count > 0) "$tag ($count)" else tag,
          selected = selectedTag == tag,
          onClick = { onSelectTag(tag) },
          modifier = Modifier.weight(1f),
        )
      }
    }
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      tags.drop(3).forEach { tag ->
        val count = allEntries.count { it.sourceTag == tag }
        FolderChip(
          label = if (count > 0) "$tag ($count)" else tag,
          selected = selectedTag == tag,
          onClick = { onSelectTag(tag) },
          modifier = Modifier.weight(1f),
        )
      }
    }
  }
}

@Composable
private fun FolderChip(
  label: String,
  selected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    shape = RoundedCornerShape(10.dp),
    color = if (selected) ElectricViolet.copy(alpha = 0.25f) else ObsidianSurface,
    modifier =
      modifier
        .clip(RoundedCornerShape(10.dp))
        .border(
          1.dp,
          if (selected) CyberCyan else ObsidianCardBorder.copy(alpha = 0.6f),
          RoundedCornerShape(10.dp),
        )
        .clickable(onClick = onClick),
  ) {
    Box(modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp), contentAlignment = Alignment.Center) {
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = if (selected) CyberCyan else MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
private fun QueuedUriRow(item: ShareableItem, onRemove: () -> Unit) {
  Surface(
    shape = RoundedCornerShape(12.dp),
    color = ObsidianSurface,
    modifier =
      Modifier.fillMaxWidth()
        .border(1.dp, CyberCyan.copy(alpha = 0.45f), RoundedCornerShape(12.dp)),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Icon(AppIcons.InsertDriveFile, contentDescription = null, tint = CyberCyan, modifier = Modifier.size(20.dp))
      Spacer(modifier = Modifier.width(10.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = item.displayName,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurface,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = Formatters.formatBytes(item.sizeBytes),
          style = MaterialTheme.typography.labelSmall,
          color = CyberCyan,
        )
      }
      IconButton(onClick = onRemove) {
        Icon(AppIcons.DeleteOutline, contentDescription = "Remove ${item.displayName}", tint = MaterialTheme.colorScheme.onSurfaceVariant)
      }
    }
  }
}

@Composable
private fun EmptyMediaStateCard(
  subSegment: SubFilterSegment,
  onUnlockMovieBox: () -> Unit,
  onPrimaryPick: () -> Unit,
) {
  Surface(
    shape = RoundedCornerShape(16.dp),
    color = ObsidianSurfaceHigh,
    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
  ) {
    Column(
      modifier = Modifier.padding(18.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Text(
        text =
          if (subSegment == SubFilterSegment.MOVIEBOX)
            "No MovieBox items visible yet in Download/d or transfer"
          else "No items found in this view",
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurface,
      )
      Text(
        text =
          if (subSegment == SubFilterSegment.MOVIEBOX)
            "Tap 'Unlock MovieBox Folder' above (select Android/data/com.community.oneroom/files/Download) or use Pick button below."
          else "Use the Pick button to choose files from system gallery or storage.",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      if (subSegment == SubFilterSegment.MOVIEBOX) {
        Button(
          onClick = onUnlockMovieBox,
          colors = ButtonDefaults.buttonColors(containerColor = CyberCyan, contentColor = ObsidianBg),
        ) {
          Text("Unlock MovieBox Folder", fontWeight = FontWeight.Bold)
        }
      } else {
        OutlinedButton(onClick = onPrimaryPick) {
          Text("Pick From Device", color = CyberCyan)
        }
      }
    }
  }
}

@Composable
private fun InstalledAppRow(
  app: InstalledAppInfo,
  selected: Boolean,
  onClick: () -> Unit,
) {
  val context = LocalContext.current
  val iconBitmap by
    produceState<ImageBitmap?>(initialValue = null, app.packageName) {
      value =
        withContext(Dispatchers.Default) {
          try {
            val drawable = context.packageManager.getApplicationIcon(app.packageName)
            drawableToBitmap(drawable)?.asImageBitmap()
          } catch (_: Throwable) {
            null
          }
        }
    }

  Surface(
    shape = RoundedCornerShape(16.dp),
    color = if (selected) ElectricViolet.copy(alpha = 0.2f) else ObsidianSurfaceHigh,
    modifier =
      Modifier.fillMaxWidth()
        .clip(RoundedCornerShape(16.dp))
        .border(
          width = if (selected) 1.5.dp else 1.dp,
          color = if (selected) CyberCyan else ObsidianCardBorder.copy(alpha = 0.7f),
          shape = RoundedCornerShape(16.dp),
        )
        .clickable(onClick = onClick)
        .minimumInteractiveComponentSize()
        .testTag("app_row_${app.packageName}"),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      if (iconBitmap != null) {
        Image(
          bitmap = iconBitmap!!,
          contentDescription = app.appName,
          modifier = Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)),
        )
      } else {
        Box(
          modifier =
            Modifier.size(44.dp)
              .clip(RoundedCornerShape(12.dp))
              .background(ElectricViolet.copy(alpha = 0.2f)),
          contentAlignment = Alignment.Center,
        ) {
          Icon(AppIcons.Apps, contentDescription = app.appName, tint = NeonViolet)
        }
      }

      Spacer(modifier = Modifier.width(12.dp))

      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = app.appName,
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onSurface,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        val bundleLabel =
          buildString {
            append("v${app.versionName} • ${Formatters.formatBytes(app.totalBundleBytes)}")
            if (app.splitPaths.isNotEmpty()) append(" • +${app.splitPaths.size} splits")
            if (app.extraDataPaths.isNotEmpty()) append(" • +OBB")
          }
        Text(
          text = bundleLabel,
          style = MaterialTheme.typography.labelSmall,
          color =
            if (app.hasSplitsOrData) CyberCyan
            else MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }

      Icon(
        imageVector =
          if (selected) Icons.Rounded.CheckCircle else AppIcons.RadioButtonUnchecked,
        contentDescription = if (selected) "Selected" else "Not selected",
        tint = if (selected) CyberCyan else MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

private fun loadCompactMediaThumbnail(context: Context, entry: LocalMediaEntry): ImageBitmap? {
  return try {
    val cr: ContentResolver = context.contentResolver
    val uri = entry.contentUriString?.let { Uri.parse(it) }

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && uri != null) {
      return try {
        cr.loadThumbnail(uri, Size(220, 220), null).asImageBitmap()
      } catch (_: Throwable) {
        null
      }
    }

    if (uri != null && entry.id.startsWith("ms")) {
      val idNum = entry.id.substringAfter('_').substringBefore('_').toLongOrNull()
      if (idNum != null) {
        @Suppress("DEPRECATION")
        val bmp =
          if (entry.category == ShareCategory.VIDEOS) {
            MediaStore.Video.Thumbnails.getThumbnail(
              cr,
              idNum,
              MediaStore.Video.Thumbnails.MINI_KIND,
              null,
            )
          } else {
            MediaStore.Images.Thumbnails.getThumbnail(
              cr,
              idNum,
              MediaStore.Images.Thumbnails.MINI_KIND,
              null,
            )
          }
        if (bmp != null) return bmp.asImageBitmap()
      }
    }

    val file = File(entry.filePath)
    if (entry.category == ShareCategory.PHOTOS && file.exists() && file.canRead()) {
      val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
      BitmapFactory.decodeFile(file.absolutePath, opts)
      var sample = 1
      val maxDim = maxOf(opts.outWidth, opts.outHeight)
      while (maxDim / sample > 240) sample *= 2
      val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
      BitmapFactory.decodeFile(file.absolutePath, decodeOpts)?.asImageBitmap()
    } else null
  } catch (_: Throwable) {
    null
  }
}

private fun drawableToBitmap(drawable: Drawable): Bitmap? {
  return try {
    if (drawable is BitmapDrawable && drawable.bitmap != null) return drawable.bitmap
    val width = drawable.intrinsicWidth.coerceIn(48, 96)
    val height = drawable.intrinsicHeight.coerceIn(48, 96)
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    drawable.setBounds(0, 0, canvas.width, canvas.height)
    drawable.draw(canvas)
    bitmap
  } catch (_: Throwable) {
    null
  }
}
