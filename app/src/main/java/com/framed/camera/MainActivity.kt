package com.framed.camera

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.framed.camera.camera.CameraViewModel
import com.framed.camera.editor.FilmLabViewModel
import com.framed.camera.ui.camera.CameraScreen
import com.framed.camera.ui.editor.FilmLabScreen
import com.framed.camera.ui.theme.FramedTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            FramedTheme {
                var hasCameraPermission by remember {
                    mutableStateOf(
                        ContextCompat.checkSelfPermission(
                            this@MainActivity,
                            Manifest.permission.CAMERA
                        ) == PackageManager.PERMISSION_GRANTED
                    )
                }
                var legacyStorageGranted by remember {
                    mutableStateOf(
                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q ||
                            ContextCompat.checkSelfPermission(
                                this@MainActivity,
                                Manifest.permission.WRITE_EXTERNAL_STORAGE
                            ) == PackageManager.PERMISSION_GRANTED
                    )
                }
                var permissionRequested by remember { mutableStateOf(false) }
                val lifecycleOwner = LocalLifecycleOwner.current

                DisposableEffect(lifecycleOwner) {
                    val observer = LifecycleEventObserver { _, event ->
                        if (event == Lifecycle.Event.ON_RESUME) {
                            hasCameraPermission = ContextCompat.checkSelfPermission(
                                this@MainActivity,
                                Manifest.permission.CAMERA
                            ) == PackageManager.PERMISSION_GRANTED
                            legacyStorageGranted = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q ||
                                ContextCompat.checkSelfPermission(
                                    this@MainActivity,
                                    Manifest.permission.WRITE_EXTERNAL_STORAGE
                                ) == PackageManager.PERMISSION_GRANTED
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
                }

                val permissionLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.RequestMultiplePermissions()
                ) {
                    hasCameraPermission = ContextCompat.checkSelfPermission(
                        this@MainActivity,
                        Manifest.permission.CAMERA
                    ) == PackageManager.PERMISSION_GRANTED
                    legacyStorageGranted = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q ||
                        ContextCompat.checkSelfPermission(
                            this@MainActivity,
                            Manifest.permission.WRITE_EXTERNAL_STORAGE
                        ) == PackageManager.PERMISSION_GRANTED
                }

                LaunchedEffect(Unit) {
                    if (!hasCameraPermission) {
                        permissionRequested = true
                        permissionLauncher.launch(
                            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                                arrayOf(Manifest.permission.CAMERA, Manifest.permission.WRITE_EXTERNAL_STORAGE)
                            } else {
                                arrayOf(Manifest.permission.CAMERA)
                            }
                        )
                    }
                }

                var capturedPath by remember { mutableStateOf<String?>(null) }
                val cameraViewModel: CameraViewModel = viewModel()
                val filmLabViewModel: FilmLabViewModel = viewModel()

                Surface(modifier = Modifier.fillMaxSize()) {
                    if (!hasCameraPermission) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically)
                        ) {
                            Text("Camera permission is required to use Framed.")
                            if (permissionRequested &&
                                !shouldShowRequestPermissionRationale(Manifest.permission.CAMERA)
                            ) {
                                Text("Enable camera access in Android Settings to continue.")
                                Button(onClick = {
                                    startActivity(
                                        android.content.Intent(
                                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                            Uri.fromParts("package", packageName, null)
                                        )
                                    )
                                }) {
                                    Text("Open App Settings")
                                }
                            } else {
                                Button(onClick = {
                                    permissionRequested = true
                                    permissionLauncher.launch(
                                        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                                            arrayOf(Manifest.permission.CAMERA, Manifest.permission.WRITE_EXTERNAL_STORAGE)
                                        } else {
                                            arrayOf(Manifest.permission.CAMERA)
                                        }
                                    )
                                }) {
                                    Text("Grant Camera Permission")
                                }
                            }
                            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q && !legacyStorageGranted) {
                                Text("Gallery export needs legacy storage access on Android 9 and earlier.")
                            }
                        }
                    } else if (capturedPath == null) {
                        CameraScreen(
                            viewModel = cameraViewModel,
                            onOpenFilmLab = { file ->
                                filmLabViewModel.loadImage(file.absolutePath)
                                capturedPath = file.absolutePath
                            },
                            onError = { msg ->
                                Toast.makeText(this@MainActivity, msg, Toast.LENGTH_SHORT).show()
                            }
                        )
                    } else {
                        FilmLabScreen(
                            viewModel = filmLabViewModel,
                            onBackToCamera = { capturedPath = null }
                        )
                    }
                }
            }
        }
    }
}
