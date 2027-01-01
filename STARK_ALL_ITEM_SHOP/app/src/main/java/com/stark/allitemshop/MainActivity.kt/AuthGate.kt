package com.stark.allitemshop
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.google.firebase.auth.FirebaseAuth

@Composable
fun AuthGate(content: @Composable () -> Unit) {
 val auth = remember { FirebaseAuth.getInstance() }
 var user by remember { mutableStateOf(auth.currentUser) }
 DisposableEffect(auth) {
  val listener = FirebaseAuth.AuthStateListener { user = it.currentUser }
  auth.addAuthStateListener(listener)
  onDispose { auth.removeAuthStateListener(listener) }
 }
 MaterialTheme {
  Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
   if (user == null) { LoginScreen(auth) } else {
    Column(modifier = Modifier.fillMaxSize()) {
     Row(modifier = Modifier.fillMaxWidth().padding(8.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
      Text(user?.email ?: "Logged in", modifier = Modifier.weight(1f))
      Button(onClick = { auth.signOut() }) { Text("Logout") }
     }
     Box(modifier = Modifier.weight(1f)) { content() }
    }
   }
  }
 }
}

@Composable
fun LoginScreen(auth: FirebaseAuth) {
 var email by remember { mutableStateOf("") }
 var password by remember { mutableStateOf("") }
 var error by remember { mutableStateOf("") }
 var loading by remember { mutableStateOf(false) }
 Column(modifier = Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center) {
  Text("STARK ALL ITEM SHOP", style = MaterialTheme.typography.headlineMedium)
  Spacer(Modifier.height(8.dp))
  Text("Login / Signup", style = MaterialTheme.typography.titleMedium)
  Spacer(Modifier.height(16.dp))
  OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Email") }, singleLine = true, modifier = Modifier.fillMaxWidth())
  Spacer(Modifier.height(12.dp))
  OutlinedTextField(value = password, onValueChange = { password = it }, label = { Text("Password") }, singleLine = true, visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth())
  if (error.isNotEmpty()) { Spacer(Modifier.height(12.dp)); Text(error, color = MaterialTheme.colorScheme.error) }
  Spacer(Modifier.height(20.dp))
  Button(enabled = !loading, modifier = Modifier.fillMaxWidth(), onClick = {
   if (email.isBlank() || password.isBlank()) { error = "Enter email and password" } else {
    loading = true; error = ""
    auth.signInWithEmailAndPassword(email.trim(), password).addOnCompleteListener { task -> loading = false; if (!task.isSuccessful) error = task.exception?.message ?: "Login failed" }
   }
  }) { Text(if (loading) "Please wait..." else "Login") }
  Spacer(Modifier.height(12.dp))
  OutlinedButton(enabled = !loading, modifier = Modifier.fillMaxWidth(), onClick = {
   if (email.isBlank() || password.isBlank()) { error = "Enter email and password" } else {
    loading = true; error = ""
    auth.createUserWithEmailAndPassword(email.trim(), password).addOnCompleteListener { task -> loading = false; if (!task.isSuccessful) error = task.exception?.message ?: "Signup failed" }
   }
  }) { Text("Signup") }
 }
}
