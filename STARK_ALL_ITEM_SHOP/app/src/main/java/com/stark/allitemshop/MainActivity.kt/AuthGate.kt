package com.stark.allitemshop
import android.util.Patterns
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException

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
    LocationTracker()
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

fun authErrorText(e: Exception?): String {
 val code = (e as? FirebaseAuthException)?.errorCode ?: ""
 val msg = e?.message ?: "Unknown error"
 return when (code) {
  "ERROR_OPERATION_NOT_ALLOWED", "ERROR_CONFIGURATION_NOT_FOUND" -> "Email/Password login Firebase Console-e ON kora nei. Admin: Firebase Console > Authentication > Sign-in method > Email/Password Enable korun. (" + code + ": " + msg + ")"
  "ERROR_EMAIL_ALREADY_IN_USE" -> "Ei email diye account already ache. Login korun. (" + msg + ")"
  "ERROR_WRONG_PASSWORD", "ERROR_INVALID_CREDENTIAL" -> "Password vul / wrong password. (" + msg + ")"
  "ERROR_USER_NOT_FOUND" -> "Ei email-e account nei. Age Signup korun. (" + msg + ")"
  "ERROR_WEAK_PASSWORD" -> "Password kompokkhe 6 character hote hobe. (" + msg + ")"
  "ERROR_INVALID_EMAIL" -> "Sothik email din / invalid email. (" + msg + ")"
  "ERROR_NETWORK_REQUEST_FAILED" -> "Internet connection check korun. (" + msg + ")"
  else -> msg + if (code.isNotEmpty()) " (" + code + ")" else ""
 }
}

@Composable
fun LoginScreen(auth: FirebaseAuth) {
 var email by remember { mutableStateOf("") }
 var password by remember { mutableStateOf("") }
 var referralCode by remember { mutableStateOf("") }
 var error by remember { mutableStateOf("") }
 var info by remember { mutableStateOf("") }
 var loading by remember { mutableStateOf(false) }
 var signupMode by remember { mutableStateOf(false) }
 fun validate(): Boolean {
  val em = email.trim()
  if (em.isEmpty() || !Patterns.EMAIL_ADDRESS.matcher(em).matches()) { error = "Sothik email din / Enter a valid email"; return false }
  if (password.length < 6) { error = "Password kompokkhe 6 character / Password must be at least 6 characters"; return false }
  return true
 }
 Column(modifier = Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center) {
  Text("STARK ALL ITEM SHOP", style = MaterialTheme.typography.headlineMedium)
  Spacer(Modifier.height(8.dp))
  Row {
   Button(enabled = !loading, onClick = { signupMode = false; error = "" }, modifier = Modifier.weight(1f)) { Text(if (!signupMode) "✓ Login" else "Login") }
   Spacer(Modifier.width(8.dp))
   Button(enabled = !loading, onClick = { signupMode = true; error = "" }, modifier = Modifier.weight(1f)) { Text(if (signupMode) "✓ Signup" else "Signup") }
  }
  Spacer(Modifier.height(16.dp))
  OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Email") }, singleLine = true, enabled = !loading, modifier = Modifier.fillMaxWidth())
  Spacer(Modifier.height(12.dp))
  OutlinedTextField(value = password, onValueChange = { password = it }, label = { Text("Password (min 6)") }, singleLine = true, enabled = !loading, visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth())
  if (error.isNotEmpty()) { Spacer(Modifier.height(12.dp)); Text(error, color = MaterialTheme.colorScheme.error) }
  if (info.isNotEmpty()) { Spacer(Modifier.height(12.dp)); Text(info, color = MaterialTheme.colorScheme.primary) }
  if (signupMode) OutlinedTextField(referralCode, { referralCode = it }, label = { Text("Referral Code (optional)") }, modifier = Modifier.fillMaxWidth())
 Spacer(Modifier.height(20.dp))
  if (loading) { CircularProgressIndicator(); Spacer(Modifier.height(12.dp)) }
  Button(enabled = !loading, modifier = Modifier.fillMaxWidth(), onClick = {
   if (loading || !validate()) return@Button
   loading = true; error = ""; info = ""
   val task = if (signupMode) auth.createUserWithEmailAndPassword(email.trim(), password) else auth.signInWithEmailAndPassword(email.trim(), password)
   task.addOnCompleteListener { t -> loading = false; if (signupMode && t.isSuccessful && referralCode.isNotBlank()) { val fdb = FirebaseFirestore.getInstance(); val code = referralCode.trim().uppercase(); fdb.collection("users").document(auth.currentUser?.uid ?: "").set(mapOf("email" to email.trim(), "referredBy" to code), com.google.firebase.firestore.SetOptions.merge()); fdb.collection("referrals").add(mapOf("referrerCode" to code, "newUserEmail" to email.trim(), "time" to System.currentTimeMillis(), "status" to "Pending", "gift" to "")) }; if (!t.isSuccessful) error = authErrorText(t.exception) }
  }) { Text(if (loading) "Please wait..." else if (signupMode) "Signup kore shop-e jan" else "Login kore shop-e jan") }
  Spacer(Modifier.height(8.dp))
  TextButton(enabled = !loading, onClick = {
   val em = email.trim()
   if (em.isEmpty() || !Patterns.EMAIL_ADDRESS.matcher(em).matches()) { error = "Age sothik email likhun / Enter valid email first"; return@TextButton }
   loading = true; error = ""; info = ""
   auth.sendPasswordResetEmail(em).addOnCompleteListener { t -> loading = false; if (t.isSuccessful) info = "Password reset email pathano hoyeche: " + em else error = authErrorText(t.exception) }
  }) { Text("Forgot password? / Password vule gechen?") }
 }
}
