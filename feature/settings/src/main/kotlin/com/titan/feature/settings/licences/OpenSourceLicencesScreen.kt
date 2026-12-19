package com.titan.feature.settings.licences

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.mikepenz.aboutlibraries.Libs
import com.mikepenz.aboutlibraries.entity.Library
import com.mikepenz.aboutlibraries.entity.License
import com.mikepenz.aboutlibraries.ui.compose.android.produceLibraries
import com.mikepenz.aboutlibraries.ui.compose.m3.LibrariesContainer
import com.titan.core.ui.theme.TitanTheme
import com.titan.feature.settings.R
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf

/** Every runtime dependency the app ships, and the licence it comes under. */
@Composable
fun OpenSourceLicencesRoute(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val libraries by produceLibraries()
    OpenSourceLicencesScreen(libraries = libraries, onBack = onBack, modifier = modifier)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OpenSourceLicencesScreen(
    libraries: Libs?,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { OpenSourceLicencesTopBar(onBack = onBack) },
    ) { innerPadding ->
        when (libraries) {
            null -> Box(
                modifier = Modifier.fillMaxSize().padding(innerPadding),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator()
            }

            else -> LibrariesContainer(
                libraries = libraries,
                modifier = Modifier.fillMaxSize().padding(innerPadding),
                showAuthor = false,
                showDescription = false,
                showVersion = true,
                showLicenseBadges = true,
            )
        }
    }
}

/** The screen's own bar. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OpenSourceLicencesTopBar(onBack: () -> Unit) {
    Column {
        TopAppBar(
            title = {
                Text(
                    text = stringResource(R.string.settings_licences),
                    style = MaterialTheme.typography.titleLarge,
                )
            },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.settings_back),
                    )
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.background,
                titleContentColor = MaterialTheme.colorScheme.onSurface,
                navigationIconContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            ),
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

// previews

private val PREVIEW_LIBRARIES = Libs(
    libraries = persistentListOf(
        previewLibrary(
            uniqueId = "androidx.room:room-runtime",
            name = "Room",
            version = "2.8.4",
            licenseName = "Apache-2.0",
        ),
        previewLibrary(
            uniqueId = "androidx.compose.ui:ui",
            name = "Compose UI",
            version = "1.9.6",
            licenseName = "Apache-2.0",
        ),
        previewLibrary(
            uniqueId = "com.google.dagger:hilt-android",
            name = "Hilt",
            version = "2.60.1",
            licenseName = "Apache-2.0",
        ),
    ),
    licenses = persistentSetOf(),
)

private fun previewLibrary(
    uniqueId: String,
    name: String,
    version: String,
    licenseName: String,
) = Library(
    uniqueId = uniqueId,
    artifactVersion = version,
    name = name,
    description = null,
    website = null,
    developers = persistentListOf(),
    organization = null,
    scm = null,
    licenses = persistentSetOf(
        License(
            name = licenseName,
            url = null,
            year = null,
            spdxId = licenseName,
            licenseContent = null,
            hash = licenseName,
        ),
    ),
    funding = persistentSetOf(),
    tag = null,
)

@Preview(name = "Open source licences", showBackground = true, heightDp = 900)
@Composable
fun OpenSourceLicencesScreenPreview() {
    TitanTheme {
        OpenSourceLicencesScreen(libraries = PREVIEW_LIBRARIES, onBack = {})
    }
}

@Preview(name = "Open source licences - loading", showBackground = true, heightDp = 900)
@Composable
fun OpenSourceLicencesScreenLoadingPreview() {
    TitanTheme {
        OpenSourceLicencesScreen(libraries = null, onBack = {})
    }
}

/** Every label at twice its size. */
@Preview(
    name = "Open source licences - twice the font",
    showBackground = true,
    heightDp = 900 * 2,
    fontScale = 2f,
)
@Composable
fun OpenSourceLicencesScreenLargeFontPreview() {
    TitanTheme {
        OpenSourceLicencesScreen(libraries = PREVIEW_LIBRARIES, onBack = {})
    }
}
