package com.devxerox.app

import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Bundle
import android.os.ParcelFileDescriptor
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import coil.compose.AsyncImage
import com.cloudinary.android.MediaManager
import com.cloudinary.android.callback.ErrorInfo
import com.cloudinary.android.callback.UploadCallback
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.ktx.auth
import com.google.firebase.firestore.ktx.firestore
import com.google.firebase.ktx.Firebase
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.tasks.await
import java.io.File
import java.io.FileOutputStream
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import java.util.zip.ZipInputStream

// --- DATA MODELS ---
data class PrintItem(
    val uri: Uri,
    val fileName: String,
    val pageCount: Int,
    val mimeType: String
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // --- CLOUDINARY INITIALIZATION ---
        val config = mapOf(
            "cloud_name" to "dkzvdu4eq",
            "secure" to true
        )
        try {
            MediaManager.init(this, config)
        } catch (e: Exception) {
            // Ignored if already initialized
        }

        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    DevXeroxApp()
                }
            }
        }
    }
}

@Composable
fun DevXeroxApp() {
    val navController = rememberNavController()
    val auth = Firebase.auth
    val currentUser = auth.currentUser
    val adminEmail = "dev@devxerox.com"

    val startDestination = if (currentUser != null) {
        if (currentUser.email == adminEmail) "admin_home" else "customer_home"
    } else "login"

    NavHost(navController = navController, startDestination = startDestination) {
        composable("login") { LoginScreen(navController, auth, adminEmail) }
        composable("register") { RegisterScreen(navController, auth) }
        composable("customer_home") { CustomerOrderScreen(navController, auth) }
        composable("admin_home") { AdminDashboardScreen(navController, auth) }
    }
}

@Composable
fun LoginScreen(navController: NavController, auth: FirebaseAuth, adminEmail: String) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(false) }
    var showForgotDialog by remember { mutableStateOf(false) }
    val context = LocalContext.current

    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text("Dev Xerox Login", style = MaterialTheme.typography.headlineLarge)
        Spacer(modifier = Modifier.height(32.dp))

        OutlinedTextField(
            value = email,
            onValueChange = { email = it },
            label = { Text("Email") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email)
        )
        Spacer(modifier = Modifier.height(16.dp))

        OutlinedTextField(
            value = password,
            onValueChange = { password = it },
            label = { Text("Password") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            trailingIcon = {
                val image = if (passwordVisible) Icons.Filled.Visibility else Icons.Filled.VisibilityOff
                IconButton(onClick = { passwordVisible = !passwordVisible }) {
                    Icon(imageVector = image, contentDescription = null)
                }
            }
        )

        // Forgot Password Align Right
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = { showForgotDialog = true }) {
                Text("Forgot Password?")
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Button(
            onClick = {
                // --- AGGRESSIVE INPUT VALIDATION ---
                if (email.isBlank() && password.isBlank()) {
                    Toast.makeText(context, "Please fill all fields", Toast.LENGTH_SHORT).show()
                } else if (email.isBlank()) {
                    Toast.makeText(context, "Email cannot be empty", Toast.LENGTH_SHORT).show()
                } else if (password.isBlank()) {
                    Toast.makeText(context, "Password cannot be empty", Toast.LENGTH_SHORT).show()
                } else if (password.length < 8) {
                    Toast.makeText(context, "Password must be at least 8 characters", Toast.LENGTH_SHORT).show()
                } else {
                    // Passed validation, attempt login
                    isLoading = true
                    auth.signInWithEmailAndPassword(email.trim(), password.trim())
                        .addOnCompleteListener { task ->
                            isLoading = false
                            if (task.isSuccessful) {
                                if (email.trim() == adminEmail) {
                                    navController.navigate("admin_home") { popUpTo("login") { inclusive = true } }
                                } else {
                                    navController.navigate("customer_home") { popUpTo("login") { inclusive = true } }
                                }
                            } else {
                                Toast.makeText(context, "Login Failed: ${task.exception?.localizedMessage}", Toast.LENGTH_LONG).show()
                            }
                        }
                }
            },
            modifier = Modifier.fillMaxWidth(),
            enabled = !isLoading
        ) {
            Text(if (isLoading) "Logging in..." else "Login")
        }

        TextButton(onClick = { navController.navigate("register") }) {
            Text("Don't have an account? Register")
        }
    }

    // --- FORGOT PASSWORD DIALOG ---
    if (showForgotDialog) {
        var resetEmail by remember { mutableStateOf(email) } // Pre-fill if they already typed something

        AlertDialog(
            onDismissRequest = { showForgotDialog = false },
            title = { Text("Reset Password") },
            text = {
                Column {
                    Text("Enter your registered email address to receive a password reset link.", style = MaterialTheme.typography.bodyMedium)
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = resetEmail,
                        onValueChange = { resetEmail = it },
                        label = { Text("Email") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (resetEmail.isNotBlank()) {
                            auth.sendPasswordResetEmail(resetEmail.trim())
                                .addOnSuccessListener {
                                    Toast.makeText(context, "Reset link sent to email!", Toast.LENGTH_LONG).show()
                                    showForgotDialog = false
                                }
                                .addOnFailureListener {
                                    Toast.makeText(context, "Error: ${it.localizedMessage}", Toast.LENGTH_LONG).show()
                                }
                        } else {
                            Toast.makeText(context, "Please enter an email", Toast.LENGTH_SHORT).show()
                        }
                    }
                ) { Text("Send Link") }
            },
            dismissButton = {
                TextButton(onClick = { showForgotDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
fun RegisterScreen(navController: NavController, auth: FirebaseAuth) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(false) }
    val context = LocalContext.current

    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text("Create Account", style = MaterialTheme.typography.headlineLarge)
        Spacer(modifier = Modifier.height(32.dp))

        OutlinedTextField(
            value = email,
            onValueChange = { email = it },
            label = { Text("Email") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email)
        )
        Spacer(modifier = Modifier.height(16.dp))

        OutlinedTextField(
            value = password,
            onValueChange = { password = it },
            label = { Text("Password (Min 8 chars)") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            trailingIcon = {
                val image = if (passwordVisible) Icons.Filled.Visibility else Icons.Filled.VisibilityOff
                IconButton(onClick = { passwordVisible = !passwordVisible }) {
                    Icon(imageVector = image, contentDescription = null)
                }
            }
        )
        Spacer(modifier = Modifier.height(24.dp))

        Button(
            onClick = {
                // --- AGGRESSIVE INPUT VALIDATION ---
                if (email.isBlank() && password.isBlank()) {
                    Toast.makeText(context, "Please fill all fields", Toast.LENGTH_SHORT).show()
                } else if (email.isBlank()) {
                    Toast.makeText(context, "Email cannot be empty", Toast.LENGTH_SHORT).show()
                } else if (password.isBlank()) {
                    Toast.makeText(context, "Password cannot be empty", Toast.LENGTH_SHORT).show()
                } else if (password.length < 8) {
                    Toast.makeText(context, "Password must be at least 8 characters", Toast.LENGTH_SHORT).show()
                } else {
                    // Passed validation, attempt registration
                    isLoading = true
                    auth.createUserWithEmailAndPassword(email.trim(), password.trim())
                        .addOnCompleteListener { task ->
                            isLoading = false
                            if (task.isSuccessful) {
                                navController.navigate("customer_home") { popUpTo("register") { inclusive = true } }
                            } else {
                                Toast.makeText(context, "Error: ${task.exception?.localizedMessage}", Toast.LENGTH_LONG).show()
                            }
                        }
                }
            },
            modifier = Modifier.fillMaxWidth(),
            enabled = !isLoading
        ) {
            Text(if (isLoading) "Registering..." else "Register")
        }

        TextButton(onClick = { navController.popBackStack() }) {
            Text("Back to Login")
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminDashboardScreen(navController: NavController, auth: FirebaseAuth) {
    var orders by remember { mutableStateOf<List<Map<String, Any>>>(emptyList()) }
    var isClearing by remember { mutableStateOf(false) } // Prevents spam-clicking
    val context = LocalContext.current
    val db = Firebase.firestore
    val scope = rememberCoroutineScope()

    // Real-time listener for new orders
    // Real-time listener with proper cleanup
    DisposableEffect(Unit) {
        val listener = db.collection("orders")
            .orderBy("timestamp", com.google.firebase.firestore.Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    // Only show the error if the user is still actually logged in
                    if (auth.currentUser != null) {
                        Toast.makeText(context, "Error loading orders: ${error.message}", Toast.LENGTH_SHORT).show()
                    }
                    return@addSnapshotListener
                }

                if (snapshot != null) {
                    val loadedOrders = snapshot.documents.mapNotNull { doc ->
                        doc.data?.plus("docId" to doc.id)
                    }
                    orders = loadedOrders
                }
            }

        // THE FIX: This deletes the listener the exact second the Admin logs out
        onDispose {
            listener.remove()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Dev Xerox Admin") },
                actions = {
                    // --- NEW: Clear Completed Orders Button ---
                    IconButton(
                        onClick = {
                            isClearing = true
                            scope.launch {
                                try {
                                    // Filter out only the orders that are finished
                                    val completedOrders = orders.filter { it["status"] == "Completed" }

                                    if (completedOrders.isEmpty()) {
                                        Toast.makeText(context, "No completed orders to clear.", Toast.LENGTH_SHORT).show()
                                        isClearing = false
                                        return@launch
                                    }

                                    // Use a Firestore Batch to delete them all at once
                                    val batch = db.batch()
                                    completedOrders.forEach { order ->
                                        val docId = order["docId"] as? String ?: return@forEach
                                        batch.delete(db.collection("orders").document(docId))
                                    }

                                    batch.commit().await()
                                    Toast.makeText(context, "Cleared all completed orders!", Toast.LENGTH_SHORT).show()
                                } catch (e: Exception) {
                                    Toast.makeText(context, "Error clearing: ${e.message}", Toast.LENGTH_SHORT).show()
                                } finally {
                                    isClearing = false
                                }
                            }
                        },
                        enabled = !isClearing
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = "Clear Completed")
                    }

                    // Logout Button
                    IconButton(onClick = {
                        auth.signOut()
                        navController.navigate("login") { popUpTo(0) }
                    }) { Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = "Logout") }
                }
            )
        }
    ) { padding ->
        if (orders.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                Text("No orders yet. Waiting for customers...")
            }
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp)) {
                items(orders) { order ->
                    AdminOrderCard(order = order, db = db, context = context)
                    Spacer(modifier = Modifier.height(12.dp))
                }
            }
        }
    }
}

@Composable
fun AdminOrderCard(order: Map<String, Any>, db: com.google.firebase.firestore.FirebaseFirestore, context: android.content.Context) {
    val orderId = order["orderId"] as? String ?: "Unknown"
    val docId = order["docId"] as? String ?: ""
    val userEmail = order["userEmail"] as? String ?: "Unknown"
    val totalPrice = order["totalPrice"] as? Long ?: 0L
    val isColor = order["isColor"] as? Boolean ?: false
    val copies = order["copies"] as? Long ?: 1L
    val status = order["status"] as? String ?: "Pending"
    val files = order["files"] as? List<Map<String, Any>> ?: emptyList()

    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (status == "Completed") MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.primaryContainer
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp).fillMaxWidth()) {
            // Header: Email and Status
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(userEmail, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                Text(status, style = MaterialTheme.typography.labelLarge, color = if (status == "Completed") MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error)
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

            // Order Details
            Text("Order ID: ${orderId.takeLast(6)}...", style = MaterialTheme.typography.bodySmall)
            Text("Copies: $copies | Color: ${if (isColor) "Yes" else "No"}", style = MaterialTheme.typography.bodyMedium)
            Text("Total: ₹$totalPrice", style = MaterialTheme.typography.titleMedium)

            Spacer(modifier = Modifier.height(8.dp))
            Text("Attached Files:", style = MaterialTheme.typography.labelLarge)

            // List of Files with Click-to-Download
            files.forEach { file ->
                val fileName = file["fileName"] as? String ?: "Unknown File"
                val fileUrl = file["url"] as? String ?: ""
                val pages = file["pages"] as? Long ?: 1L

                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("- $fileName ($pages pgs)", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))

                    if (fileUrl.isNotEmpty()) {
                        Button(
                            onClick = {
                                // This launches the phone's browser/downloader directly to the Cloudinary URL!
                                val intent = android.content.Intent(android.content.Intent.ACTION_VIEW, Uri.parse(fileUrl))
                                context.startActivity(intent)
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary)
                        ) {
                            Text("Download")
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Action Buttons
            if (status == "Pending") {
                Button(
                    onClick = {
                        db.collection("orders").document(docId).update("status", "Completed")
                            .addOnSuccessListener { Toast.makeText(context, "Marked as Completed", Toast.LENGTH_SHORT).show() }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Mark as Completed")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomerOrderScreen(navController: NavController, auth: com.google.firebase.auth.FirebaseAuth) {
    var selectedItems by remember { mutableStateOf<List<PrintItem>>(emptyList()) }
    var copies by remember { mutableIntStateOf(1) }
    var isColor by remember { mutableStateOf(false) }
    var isUploading by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    // EXACT MIME TYPES for Images, PDFs, Office, Archives, and CDR
    val allowedMimeTypes = arrayOf(
        "image/*",
        "application/pdf",
        "application/msword", // .doc
        "application/vnd.openxmlformats-officedocument.wordprocessingml.document", // .docx
        "application/vnd.ms-powerpoint", // .ppt
        "application/vnd.openxmlformats-officedocument.presentationml.presentation", // .pptx
        "application/zip",
        "application/x-zip-compressed",
        "application/x-rar-compressed",
        "application/x-7z-compressed",
        "application/x-tar",
        "application/cdr", "application/coreldraw", "application/x-cdr", "image/x-cdr" // CDR Variants
    )

    val multiDocPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris: List<Uri> ->
        val newList = mutableListOf<PrintItem>()
        val maxSizeBytes = 10_485_760L // 10 MB Cloudinary Limit

        for (uri in uris) {
            val fileSize = getFileSizeFromUri(context, uri)
            val name = getFileNameFromUri(context, uri)

            // If the file is too big, skip it and warn the user
            if (fileSize > maxSizeBytes) {
                Toast.makeText(context, "$name is too large! Maximum size is 10MB.", Toast.LENGTH_LONG).show()
                continue
            }

            val mime = context.contentResolver.getType(uri) ?: ""
            val pages = when {
                mime == "application/pdf" -> countPdfPages(context, uri)
                mime.contains("zip") -> countZipEntries(context, uri)
                else -> 1
            }
            newList.add(PrintItem(uri, name, pages, mime))
        }
        selectedItems = selectedItems + newList
    }

    val totalPages = selectedItems.sumOf { it.pageCount }
    val estimatedPrice = totalPages * copies * (if (isColor) 10 else 2)

    Scaffold(
        topBar = {
            TopAppBar(title = { Text("Dev Xerox Order") }, actions = {
                IconButton(onClick = { auth.signOut(); navController.navigate("login") { popUpTo(0) } }) { Icon(Icons.AutoMirrored.Filled.ExitToApp, null) }
            })
        }
    ) { padding ->
        Column(modifier = Modifier.padding(padding).padding(16.dp)) {
            Button(
                onClick = { multiDocPickerLauncher.launch(allowedMimeTypes) },
                modifier = Modifier.fillMaxWidth(),
                enabled = !isUploading
            ) { Text("Select Multiple Files") }

            Spacer(modifier = Modifier.height(16.dp))

            LazyColumn(modifier = Modifier.weight(1f)) {
                items(selectedItems) { item ->
                    Card(modifier = Modifier.padding(vertical = 4.dp).fillMaxWidth()) {
                        Row(modifier = Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            if (item.mimeType.startsWith("image/")) {
                                AsyncImage(
                                    model = item.uri, contentDescription = null,
                                    modifier = Modifier.size(50.dp).clip(RoundedCornerShape(4.dp)), contentScale = ContentScale.Crop
                                )
                            } else {
                                Icon(Icons.Default.Description, null, modifier = Modifier.size(50.dp))
                            }
                            Column(modifier = Modifier.weight(1f).padding(start = 12.dp)) {
                                Text(item.fileName, style = MaterialTheme.typography.bodyMedium, maxLines = 1)
                                Text("${item.pageCount} Page(s)", style = MaterialTheme.typography.bodySmall)
                            }
                            IconButton(onClick = { selectedItems = selectedItems - item }, enabled = !isUploading) {
                                Icon(Icons.Default.Delete, null, tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }

            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                Column(modifier = Modifier.padding(16.dp).fillMaxWidth()) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Color Print")
                        Switch(checked = isColor, onCheckedChange = { isColor = it }, enabled = !isUploading)
                    }
                    Text("Total Pages: $totalPages", style = MaterialTheme.typography.titleMedium)
                    Text("Grand Total: ₹$estimatedPrice", style = MaterialTheme.typography.headlineSmall)

                    Button(
                        onClick = {
                            isUploading = true
                            scope.launch {
                                try {
                                    val db = Firebase.firestore
                                    val orderId = java.util.UUID.randomUUID().toString()
                                    val uploadedFilesData = mutableListOf<Map<String, Any>>()

                                    for (item in selectedItems) {
                                        val downloadUrl = uploadToCloudinary(context, item.uri, "dev_xerox_preset", item.fileName)
                                        uploadedFilesData.add(mapOf("fileName" to item.fileName, "pages" to item.pageCount, "url" to downloadUrl))
                                    }

                                    val orderData = hashMapOf(
                                        "userEmail" to (auth.currentUser?.email ?: "Unknown"), "orderId" to orderId,
                                        "totalPrice" to estimatedPrice, "isColor" to isColor, "copies" to copies,
                                        "status" to "Pending", "timestamp" to com.google.firebase.firestore.FieldValue.serverTimestamp(),
                                        "files" to uploadedFilesData
                                    )

                                    db.collection("orders").document(orderId).set(orderData).await()
                                    selectedItems = emptyList()
                                    Toast.makeText(context, "Order Placed Successfully!", Toast.LENGTH_LONG).show()
                                } catch (e: Exception) {
                                    Toast.makeText(context, "Upload Error: ${e.message}", Toast.LENGTH_LONG).show()
                                } finally {
                                    isUploading = false
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp), enabled = selectedItems.isNotEmpty() && !isUploading
                    ) { Text(if (isUploading) "Uploading to Cloud..." else "Place Order") }
                }
            }
        }
    }
}

// --- HELPER FUNCTIONS ---

// --- HELPER FUNCTIONS ---

// --- HELPER FUNCTIONS ---

suspend fun uploadToCloudinary(context: android.content.Context, uri: Uri, presetName: String, originalFileName: String): String = suspendCancellableCoroutine { continuation ->
    // 1. Clean the filename to prevent upload crashes
    val sanitizedName = originalFileName.replace("[^a-zA-Z0-9.\\-_]".toRegex(), "_")

    // 2. THE FIX: Create a temporary physical file using the ACTUAL file name
    val tempFile = File(context.cacheDir, sanitizedName)

    try {
        // Copy the generic URI stream into our named physical file
        context.contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(tempFile).use { output ->
                input.copyTo(output)
            }
        }

        // 3. Upload the absolute path of the named file, NOT the URI
        MediaManager.get().upload(tempFile.absolutePath)
            .unsigned(presetName)
            .option("resource_type", "auto")
            .callback(object : UploadCallback {
                override fun onStart(requestId: String) {}
                override fun onProgress(requestId: String, bytes: Long, totalBytes: Long) {}

                override fun onSuccess(requestId: String, resultData: Map<*, *>) {
                    tempFile.delete() // Clean up the cache to save space
                    continuation.resume(resultData["secure_url"].toString())
                }

                override fun onError(requestId: String, error: ErrorInfo) {
                    tempFile.delete() // Clean up on error
                    continuation.resumeWithException(Exception(error.description))
                }

                override fun onReschedule(requestId: String, error: ErrorInfo) {}
            }).dispatch()

    } catch (e: Exception) {
        tempFile.delete()
        continuation.resumeWithException(e)
    }
}

// BULLETPROOF FILENAME EXTRACTOR
fun getFileNameFromUri(context: android.content.Context, uri: Uri): String {
    var result: String? = null

    try {
        result = androidx.documentfile.provider.DocumentFile.fromSingleUri(context, uri)?.name
    } catch (e: Exception) { /* Ignored */ }

    if (result.isNullOrBlank() && uri.scheme == "content") {
        try {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val index = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                    if (index >= 0) result = cursor.getString(index)
                }
            }
        } catch (e: Exception) { /* Ignored */ }
    }

    if (result.isNullOrBlank()) {
        result = uri.path?.substringAfterLast('/')
    }

    if (result.isNullOrBlank() || result == "null" || result == "file") {
        result = "document" // Give it a real word if it's completely blank
    }

    // AGGRESSIVE EXTENSION FIX
    if (!result!!.contains(".")) {
        val mimeType = context.contentResolver.getType(uri)
        val extension = android.webkit.MimeTypeMap.getSingleton().getExtensionFromMimeType(mimeType)

        if (extension != null) {
            result = "$result.$extension"
        } else {
            // Manual fallbacks if Android's system fails to find the extension
            when {
                mimeType?.startsWith("image/") == true -> result = "$result.jpg"
                mimeType == "application/pdf" -> result = "$result.pdf"
                mimeType == "application/zip" -> result = "$result.zip"
                mimeType?.contains("word") == true -> result = "$result.docx"
                mimeType?.contains("presentation") == true -> result = "$result.pptx"
                mimeType?.contains("rar") == true -> result = "$result.rar"
                else -> result = "$result.bin" // Absolute last resort
            }
        }
    }

    return result!!
}

fun countPdfPages(context: android.content.Context, uri: Uri): Int {
    return try {
        context.contentResolver.openInputStream(uri)?.use { inputStream ->
            val tempFile = File(context.cacheDir, "temp_pdf_count.pdf")
            FileOutputStream(tempFile).use { output -> inputStream.copyTo(output) }
            val fd = ParcelFileDescriptor.open(tempFile, ParcelFileDescriptor.MODE_READ_ONLY)
            val renderer = PdfRenderer(fd)
            val count = renderer.pageCount
            renderer.close()
            fd.close()
            tempFile.delete()
            count
        } ?: 1
    } catch (e: Exception) {
        1
    }
}

fun countZipEntries(context: android.content.Context, uri: Uri): Int {
    var count = 0
    try {
        context.contentResolver.openInputStream(uri)?.use { inputStream ->
            ZipInputStream(inputStream).use { zipStream ->
                var entry = zipStream.nextEntry
                while (entry != null) {
                    // Only count actual files, ignore folders
                    if (!entry.isDirectory) {
                        count++
                    }
                    zipStream.closeEntry()
                    entry = zipStream.nextEntry
                }
            }
        }
    } catch (e: Exception) {
        return 1 // Fallback if the ZIP is corrupted
    }
    return if (count > 0) count else 1
}

// --- NEW: Gets the file size in bytes ---
fun getFileSizeFromUri(context: android.content.Context, uri: Uri): Long {
    try {
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val sizeIndex = cursor.getColumnIndex(android.provider.OpenableColumns.SIZE)
            if (cursor.moveToFirst() && sizeIndex >= 0) {
                return cursor.getLong(sizeIndex)
            }
        }
    } catch (e: Exception) { /* Ignored */ }
    return 0L
}