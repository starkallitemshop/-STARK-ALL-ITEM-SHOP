package com.stark.allitemshop
import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.net.Uri
import android.os.Bundle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun fmtTime(ms: Long): String = if (ms <= 0L) "-" else SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date(ms))

fun saveLocationToActiveOrders(loc: Location) {
 val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
 val db = FirebaseFirestore.getInstance()
 db.collection("orders").whereEqualTo("customerUid", uid).get().addOnSuccessListener { snap ->
  for (doc in snap.documents) {
   val st = doc.getString("status") ?: "New"
   if (st == "New" || st == "Accepted") doc.reference.update(mapOf("customerLat" to loc.latitude, "customerLng" to loc.longitude, "locationUpdatedAt" to System.currentTimeMillis()))
  }
 }
}

@Composable
fun LocationTracker() {
 val context = LocalContext.current
 var granted by remember { mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) }
 val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it }
 LaunchedEffect(Unit) { if (!granted) launcher.launch(Manifest.permission.ACCESS_FINE_LOCATION) }
 DisposableEffect(granted) {
  if (!granted) return@DisposableEffect onDispose { }
  val lm = context.getSystemService(LocationManager::class.java)
  val listener = object : LocationListener {
   override fun onLocationChanged(loc: Location) { saveLocationToActiveOrders(loc) }
   override fun onProviderEnabled(p: String) { }
   override fun onProviderDisabled(p: String) { }
   @Deprecated("deprecated") override fun onStatusChanged(p: String?, s: Int, e: Bundle?) { }
  }
  try {
   lm.getLastKnownLocation(LocationManager.GPS_PROVIDER)?.let { saveLocationToActiveOrders(it) }
   lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)?.let { saveLocationToActiveOrders(it) }
   lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 60000L, 10f, listener)
   lm.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, 60000L, 10f, listener)
  } catch (e: Exception) { }
  onDispose { try { lm.removeUpdates(listener) } catch (e: Exception) { } }
 }
}

@Composable
fun MyOrdersSection() {
 val uid = FirebaseAuth.getInstance().currentUser?.uid
 var orders by remember { mutableStateOf<List<Map<String, Any?>>>(emptyList()) }
 var error by remember { mutableStateOf("") }
 DisposableEffect(uid) {
  if (uid == null) return@DisposableEffect onDispose { }
  val reg = FirebaseFirestore.getInstance().collection("orders").whereEqualTo("customerUid", uid).addSnapshotListener { snap, e ->
   if (e != null) { error = e.message ?: "Error"; return@addSnapshotListener }
   orders = snap?.documents?.map { d -> d.data.orEmpty() + ("id" to d.id) }?.sortedByDescending { (it["createdAt"] as? Number)?.toLong() ?: 0L } ?: emptyList()
  }
  onDispose { reg.remove() }
 }
 Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
  Text("My Orders / Order History (আমার অর্ডার)", style = MaterialTheme.typography.titleLarge)
  if (error.isNotEmpty()) Text(error, color = MaterialTheme.colorScheme.error)
  if (orders.isEmpty()) Text("No orders yet / এখনো কোনো অর্ডার নেই")
  for (o in orders) {
   Card(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
    Column(modifier = Modifier.padding(12.dp)) {
     Text("Status: " + (o["status"] ?: "New"), style = MaterialTheme.typography.titleMedium)
     Text((o["itemsText"] ?: "").toString())
     Text("Total: ₹" + (o["total"] ?: ""))
     Text("Date: " + fmtTime((o["createdAt"] as? Number)?.toLong() ?: 0L))
     Text("Order updates:", style = MaterialTheme.typography.titleSmall)
     val hist = o["statusHistory"] as? List<*>
     if (hist.isNullOrEmpty()) Text("• " + (o["status"] ?: "New") + " - " + fmtTime((o["createdAt"] as? Number)?.toLong() ?: 0L))
     else for (h in hist) { val m = h as? Map<*, *>; if (m != null) Text("• " + m["status"] + " - " + fmtTime((m["time"] as? Number)?.toLong() ?: 0L)) }
    }
   }
  }
 }
}

@Composable
fun AdminLocationInfo(orderId: String) {
 val context = LocalContext.current
 var data by remember { mutableStateOf<Map<String, Any?>>(emptyMap()) }
 DisposableEffect(orderId) {
  val reg = FirebaseFirestore.getInstance().collection("orders").document(orderId).addSnapshotListener { snap, e -> if (snap != null && snap.exists()) data = snap.data.orEmpty() }
  onDispose { reg.remove() }
 }
 val lat = (data["customerLat"] as? Number)?.toDouble()
 val lng = (data["customerLng"] as? Number)?.toDouble()
 Column {
  Text("Customer email: " + (data["customerEmail"] ?: "-"))
  if (lat != null && lng != null) {
   Text("Live location: " + lat + ", " + lng)
   Text("Location updated: " + fmtTime((data["locationUpdatedAt"] as? Number)?.toLong() ?: 0L))
   Button(onClick = { try { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("geo:" + lat + "," + lng + "?q=" + lat + "," + lng + "(Customer)"))) } catch (e: Exception) { } }) { Text("Open Map") }
  } else Text("Live location: not shared / permission not given")
 }
}

@Composable
fun CustomerCareSection() {
 val context = LocalContext.current
 Card(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
  Column(modifier = Modifier.padding(12.dp)) {
   Text("Customer Care", style = MaterialTheme.typography.titleLarge)
   Text("Phone: 7001860036")
   Row {
    Button(onClick = { try { context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:7001860036"))) } catch (e: Exception) { } }, modifier = Modifier.weight(1f)) { Text("Call 7001860036") }
    Spacer(Modifier.width(8.dp))
    Button(onClick = { try { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/917001860036"))) } catch (e: Exception) { } }, modifier = Modifier.weight(1f)) { Text("WhatsApp") }
   }
  }
 }
}
