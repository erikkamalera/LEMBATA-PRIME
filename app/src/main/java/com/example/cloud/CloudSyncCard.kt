package com.example.cloud

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.ui.screens.aimusic.AiStudioColors
import com.example.ui.screens.aimusic.StudioCard
import com.example.ui.screens.aimusic.StudioSectionHeader
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface CloudProjectsUiState {
    data object Loading : CloudProjectsUiState
    data class Success(val projects: List<CloudStudioProject>) : CloudProjectsUiState
    data class Error(val message: String) : CloudProjectsUiState
}

class CloudProjectsViewModel(
    private val userId: String,
    private val repo: CloudProjectsRepository
) : ViewModel() {

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    val projectsState: StateFlow<CloudProjectsUiState> = repo.observeProjects(userId)
        .map<List<CloudStudioProject>, CloudProjectsUiState> { CloudProjectsUiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            emit(CloudProjectsUiState.Error(rootError.message ?: "Gagal memuat proyek cloud."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = CloudProjectsUiState.Loading
        )

    init {
        viewModelScope.launch {
            repo.syncCurrentUserProfile()
        }
    }

    fun saveProject(title: String, projectType: String, aspectRatio: String, clipCount: Int, summary: String?) {
        viewModelScope.launch {
            val res = repo.saveProject(title, projectType, aspectRatio, clipCount, summary)
            _statusMessage.value = if (res.isSuccess) {
                "Proyek '$title' berhasil disinkronkan ke Cloud Firestore."
            } else {
                res.exceptionOrNull()?.localizedMessage ?: "Gagal menyimpan proyek ke cloud."
            }
        }
    }

    fun deleteProject(projectId: String) {
        viewModelScope.launch {
            val res = repo.deleteProject(projectId)
            _statusMessage.value = if (res.isSuccess) {
                "Proyek cloud dihapus."
            } else {
                res.exceptionOrNull()?.localizedMessage ?: "Gagal menghapus proyek cloud."
            }
        }
    }

    fun clearStatus() {
        _statusMessage.value = null
    }
}

/**
 * Auth-gated Cloud Firestore sync card using Google Sign-In via Jetpack Credential Manager.
 * Safely scopes Firestore listeners inside key(uid) + viewModel(key = uid).
 */
@Composable
fun CloudSyncCard(
    currentTitle: String,
    projectType: String,
    aspectRatio: String,
    clipCount: Int,
    summary: String? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var isSigningIn by remember { mutableStateOf(false) }
    var authError by remember { mutableStateOf<String?>(null) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    LaunchedEffect(Unit) {
        if (currentUser == null) {
            attemptGoogleAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = { currentUser = Firebase.auth.currentUser },
                onUnauthenticated = {},
                scope = scope
            )
        }
    }

    StudioCard(accent = AiStudioColors.Blue) {
        StudioSectionHeader(
            title = "Cloud Sync & Proyek Firebase",
            subtitle = if (currentUser != null) "Tersinkron ke akun ${currentUser?.email ?: currentUser?.displayName ?: "Google"}"
            else "Simpan metadata & catatan proyek lintas perangkat via Google Sign-In",
            accent = AiStudioColors.Blue,
            badge = if (currentUser != null) "ONLINE" else "LOGIN"
        )

        val user = currentUser
        if (user == null) {
            Text(
                "Masuk dengan Google untuk menyimpan daftar proyek studio Anda secara aman di Cloud Firestore (terisolasi khusus untuk akun Anda).",
                color = Color.White.copy(alpha = 0.78f),
                fontSize = 12.sp
            )
            authError?.let { err ->
                Text(err, color = AiStudioColors.Red, fontSize = 11.sp)
            }
            Button(
                onClick = {
                    isSigningIn = true
                    authError = null
                    onGoogleSignInClicked(
                        context = context,
                        credentialManager = credentialManager,
                        onAuthSuccess = {
                            isSigningIn = false
                            currentUser = Firebase.auth.currentUser
                        },
                        onAuthError = { msg ->
                            isSigningIn = false
                            authError = msg
                        },
                        scope = scope,
                        onAuthCancelled = { isSigningIn = false }
                    )
                },
                enabled = !isSigningIn,
                colors = ButtonDefaults.buttonColors(containerColor = AiStudioColors.Blue, contentColor = Color(0xFF040720)),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("cloud_google_signin_btn")
            ) {
                if (isSigningIn) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color(0xFF040720), strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                    Text("Menghubungkan...", fontWeight = FontWeight.Bold)
                } else {
                    Text("Masuk dengan Google", fontWeight = FontWeight.Bold)
                }
            }
        } else {
            val uid = user.uid
            key(uid) {
                val repo = remember(context) { CloudProjectsRepository(context) }
                val vm: CloudProjectsViewModel = viewModel(
                    key = uid,
                    factory = viewModelFactory {
                        initializer { CloudProjectsViewModel(uid, repo) }
                    }
                )
                val projectsState by vm.projectsState.collectAsStateWithLifecycle()
                val statusMsg by vm.statusMessage.collectAsStateWithLifecycle()

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            vm.saveProject(
                                title = currentTitle,
                                projectType = projectType,
                                aspectRatio = aspectRatio,
                                clipCount = clipCount,
                                summary = summary
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = AiStudioColors.Cyan, contentColor = Color(0xFF040720)),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("cloud_save_project_btn")
                    ) {
                        Icon(Icons.Default.CloudUpload, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Simpan ke Cloud", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                    OutlinedButton(
                        onClick = {
                            signOutGoogleAccount(credentialManager, scope) {
                                currentUser = null
                            }
                        },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("cloud_signout_btn")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Keluar akun Google", tint = Color.White)
                    }
                }

                statusMsg?.let { msg ->
                    Text(msg, color = AiStudioColors.Green, fontSize = 11.sp)
                }

                when (val st = projectsState) {
                    is CloudProjectsUiState.Loading -> {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = AiStudioColors.Cyan)
                            Text("Memuat proyek cloud...", color = Color.White.copy(alpha = 0.7f), fontSize = 11.sp)
                        }
                    }
                    is CloudProjectsUiState.Error -> {
                        Text("Error Firestore: ${st.message}", color = AiStudioColors.Red, fontSize = 11.sp)
                    }
                    is CloudProjectsUiState.Success -> {
                        if (st.projects.isEmpty()) {
                            Text("Belum ada proyek yang tersinkron di cloud.", color = Color.White.copy(alpha = 0.6f), fontSize = 11.sp)
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                st.projects.take(6).forEach { proj ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(Color.White.copy(alpha = 0.05f), RoundedCornerShape(10.dp))
                                            .border(1.dp, AiStudioColors.Blue.copy(alpha = 0.25f), RoundedCornerShape(10.dp))
                                            .padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Default.CloudDone, contentDescription = null, tint = AiStudioColors.Green, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(proj.title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text("${proj.aspectRatio} • ${proj.clipCount} klip • ${proj.projectType}", color = AiStudioColors.Cyan, fontSize = 10.sp)
                                        }
                                        IconButton(onClick = { vm.deleteProject(proj.id) }) {
                                            Icon(Icons.Default.Delete, contentDescription = "Hapus proyek cloud", tint = AiStudioColors.Red)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
