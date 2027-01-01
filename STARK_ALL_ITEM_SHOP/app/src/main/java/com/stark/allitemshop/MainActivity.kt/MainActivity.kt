package com.stark.allitemshop
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.graphics.asImageBitmap

import android.os.Bundle
import androidx.compose.ui.platform.LocalContext
import java.util.UUID
import com.google.firebase.storage.FirebaseStorage
import coil.compose.AsyncImage
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Box
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.Query

private data class Product(

    val id: String = "",
    val name: String = "",
    val price: Int = 0,
    val detail: String = "", val stock: Long = 0, val mrp: Long = 0
, val imageUrl: String = "", val imageBase64: String = "", val videoUrl: String = "", val category: String = "")
@Composable fun ProductPhoto(imageUrl: String, sizeDp: Int = 72, imageBase64: String = "") {
 val bmp = remember(imageBase64) { try { if (imageBase64.isBlank()) null else { val bytes = android.util.Base64.decode(imageBase64, android.util.Base64.DEFAULT); android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size) } } catch (e: Exception) { null } }
 if (bmp != null) androidx.compose.foundation.Image(bitmap = bmp.asImageBitmap(), contentDescription = "Product photo", modifier = Modifier.size(sizeDp.dp).clip(RoundedCornerShape(10.dp)).background(Color(0xFFE8E8E8)), contentScale = ContentScale.Crop)
 else if (imageUrl.isNotBlank()) AsyncImage(model = coil.request.ImageRequest.Builder(androidx.compose.ui.platform.LocalContext.current).data(imageUrl).crossfade(true).memoryCachePolicy(coil.request.CachePolicy.ENABLED).diskCachePolicy(coil.request.CachePolicy.ENABLED).build(), contentDescription = "Product photo", modifier = Modifier.size(sizeDp.dp).clip(RoundedCornerShape(10.dp)).background(Color(0xFFE8E8E8)), contentScale = ContentScale.Crop)
 else Box(Modifier.size(sizeDp.dp).clip(RoundedCornerShape(10.dp)).background(Color(0xFFE8E8E8)), contentAlignment = Alignment.Center) { Text("No photo", style = MaterialTheme.typography.bodySmall) }
}

private data class ShopOrder(
    val id: String = "",
    val customer: String = "",
    val phone: String = "",
    val address: String = "",
    val payment: String = "",
    val total: Int = 0,
    val status: String = "New",
    val itemsText: String = "", val couponCode: String = "", val discount: Int = 0, val payableTotal: Int = 0
)

private val Forest = Color(0xFF17251F)
private val Gold = Color(0xFFE7C78A)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { var showSplash by remember { mutableStateOf(true) }; LaunchedEffect(Unit) { kotlinx.coroutines.delay(1800); showSplash = false }; if (showSplash) SplashScreen() else  AuthGate { StarkShopApp() } }
    }
}

@Composable
fun StarkShopApp() {
    val db = remember { FirebaseFirestore.getInstance() }
    var products by remember { mutableStateOf(listOf<Product>()) }
    var orders by remember { mutableStateOf(listOf<ShopOrder>()) }

    var cart by remember { mutableStateOf(mapOf<String, Int>()) }
    var adminMode by remember { mutableStateOf(false) }
 val isAdmin = FirebaseAuth.getInstance().currentUser?.email?.equals("romeosarkar2000@gmail.com", ignoreCase = true) == true
    var editingId by remember { mutableStateOf<String?>(null) }; var newName by remember { mutableStateOf("") }
    var newPrice by remember { mutableStateOf("") }; var newMrp by remember { mutableStateOf("") }
    var newDetail by remember { mutableStateOf("") }
 var newImageUrl by remember { mutableStateOf("") }; var newStock by remember { mutableStateOf("10") }; var newCategory by remember { mutableStateOf("") }; var newVideoUrl by remember { mutableStateOf("") }; var newImageBase64 by remember { mutableStateOf("") }; val pickerCtx = LocalContext.current
 var uploadingImage by remember { mutableStateOf(false) }
 val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
 if (uri != null) { uploadingImage = true; try { val input = pickerCtx.contentResolver.openInputStream(uri); var bmp = android.graphics.BitmapFactory.decodeStream(input); input?.close(); val scale = minOf(1f, 800f / maxOf(bmp.width, bmp.height)); if (scale < 1f) bmp = android.graphics.Bitmap.createScaledBitmap(bmp, (bmp.width*scale).toInt(), (bmp.height*scale).toInt(), true); var quality = 80; var encoded = ""; do { val out = java.io.ByteArrayOutputStream(); bmp.compress(android.graphics.Bitmap.CompressFormat.JPEG, quality, out); encoded = android.util.Base64.encodeToString(out.toByteArray(), android.util.Base64.NO_WRAP); quality -= 15 } while (encoded.length > 500000 && quality > 10); newImageBase64 = encoded; newImageUrl = "" } catch (e: Exception) { }; uploadingImage = false }
}
    var customer by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var payment by remember { mutableStateOf("Cash on Delivery") }
    var message by remember { mutableStateOf("Welcome to your neighbourhood store.") }

    // Live Products Listener
    DisposableEffect(Unit) {
        val reg = db.collection("products")
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    message = "Product load error: ${error.message}"
                    return@addSnapshotListener
                }
                if (snapshot != null) {
                    products = snapshot.documents.mapNotNull { doc ->
                        val name = doc.get("name")?.toString()?.trim() ?: return@mapNotNull null
                        val rawPrice = doc.get("price")
                        val price = when (rawPrice) {
                            is Number -> rawPrice.toInt()
                            is String -> rawPrice.toIntOrNull()
                            else -> null
                        } ?: return@mapNotNull null
                        val detail = doc.get("description")?.toString() ?: ""; val imageUrl = doc.get("imageUrl")?.toString() ?: ""; val imageBase64 = doc.get("imageBase64")?.toString() ?: ""; val videoUrl = doc.get("videoUrl")?.toString() ?: ""; val mrp = ((doc.get("mrp") as? Number)?.toLong() ?: doc.get("mrp")?.toString()?.toDoubleOrNull()?.toLong() ?: 0L)
                        Product(doc.id, name, price, detail, ((doc.get("stock") as? Number)?.toLong() ?: doc.get("stock")?.toString()?.toDoubleOrNull()?.toLong() ?: 0L), mrp, imageUrl, imageBase64, videoUrl)
                    }
                }
            }
        onDispose { reg.remove() }
    }

    // Live Orders Listener (Only active in Admin Mode)
    DisposableEffect(adminMode) {
        if (!adminMode || !isAdmin) return@DisposableEffect onDispose {}
        val reg = db.collection("orders")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    message = "Orders load error: ${error.message}"
                    return@addSnapshotListener
                }
                if (snapshot != null) {
                    orders = snapshot.documents.map { doc ->
                        val itemsMap = doc.get("items") as? Map<*, *>
                        val itemsSummary = itemsMap?.entries?.joinToString(", ") { "${it.key} x${it.value}" } ?: ""
                        val totalRaw = doc.get("total")
                        val totalVal = if (totalRaw is Number) totalRaw.toInt() else 0
                        ShopOrder(
                            id = doc.id,
                            customer = doc.get("customer")?.toString() ?: "",
                            phone = doc.get("phone")?.toString() ?: "",
                            address = doc.get("address")?.toString() ?: "",
                            payment = doc.get("payment")?.toString() ?: "",
                            total = totalVal,
                            status = doc.get("status")?.toString() ?: "New",
                            itemsText = itemsSummary, couponCode = doc.get("couponCode")?.toString() ?: "", discount = (doc.get("discount") as? Number)?.toInt() ?: 0, payableTotal = (doc.get("payableTotal") as? Number)?.toInt() ?: totalVal
                        )
                    }
                }
            }
        onDispose { reg.remove() }
    }

    val total = products.sumOf { it.price * (cart[it.name] ?: 0) }

    NewProductWatcher(db, isAdmin); NotificationWatcher(db, FirebaseAuth.getInstance().currentUser?.email ?: "", isAdmin); UpdateChecker(); MaterialTheme(colorScheme = lightColorScheme(primary = Forest, secondary = Gold)) {
 var orderSection by remember { mutableStateOf("New") }; var adminSection by remember { mutableStateOf("Add") }; var tab by remember { mutableStateOf("Home") }; var search by remember { mutableStateOf("") }; var showRecords by remember { mutableStateOf(false) }
 val prefsCtx = LocalContext.current; val prefs = remember { prefsCtx.getSharedPreferences("stark", 0) }; var productsLoaded by remember { mutableStateOf(false) }; var sortMode by remember { mutableStateOf("Popular") }; var selectedName by remember { mutableStateOf<String?>(null) }; var detailQty by remember { mutableStateOf(1) }; var recent by remember { mutableStateOf(prefs.getStringSet("recent_set", emptySet())?.toSet() ?: emptySet<String>()) }; var wishlist by remember { mutableStateOf(prefs.getStringSet("wishlist_set", emptySet())?.toSet() ?: emptySet<String>()) }; var dark by remember { mutableStateOf(prefs.getBoolean("dark", false)) }
 LaunchedEffect(tab) { adminMode = (tab == "Admin") }
 MaterialTheme(colorScheme = if (dark) darkColorScheme(primary = Color(0xFFFF5A36), background = Color(0xFF0F172A), surface = Color(0xFF1E293B)) else lightColorScheme(primary = Color(0xFFFF5A36), background = Color(0xFFF8F9FA), surface = Color.White, onSurface = Color(0xFF1E293B), onBackground = Color(0xFF1E293B))) {
        Scaffold(bottomBar = { NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
 NavigationBarItem(selected = tab == "Home", onClick = { tab = "Home"; adminMode = false }, icon = { Text("🏠") }, label = { Text(if (prefs.getString("lang", "EN") == "BN") "হোম" else "Home", fontSize=10.sp, maxLines=1) })
 NavigationBarItem(selected = tab == "Cart", onClick = { tab = "Cart"; adminMode = false }, icon = { Text("🛒") }, label = { Text("Cart (${cart.values.sum()})") })
 NavigationBarItem(selected = tab == "History", onClick = { tab = "History"; adminMode = false }, icon = { Text("🧾") }, label = { Text(if (prefs.getString("lang", "EN") == "BN") "ইতিহাস" else "History", fontSize=10.sp, maxLines=1) })
 NavigationBarItem(selected = tab == "Referral", onClick = { tab = "Referral"; adminMode = false }, icon = { Text("🎁") }, label = { Text(if (prefs.getString("lang", "EN") == "BN") "রেফারাল" else "Referral", fontSize=10.sp, maxLines=1) })
 NavigationBarItem(selected = tab == "Settings", onClick = { tab = "Settings"; adminMode = false }, icon = { Text("⚙") }, label = { Text(if (prefs.getString("lang", "EN") == "BN") "সেটিংস" else "Settings", fontSize=10.sp, maxLines=1) })
 if (isAdmin) NavigationBarItem(selected = tab == "Admin", onClick = { tab = "Admin"; adminMode = true }, icon = { Text("🛠") }, label = { Text("Admin", fontSize=10.sp, maxLines=1) })
 } }, containerColor = Color(0xFFF6F5EF), content = { padding ->
            if (tab == "Home") { Column(Modifier.fillMaxSize().padding(padding).padding(10.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) { HomeHeader(cart.values.sum()) { tab = "Cart"; adminMode = false }; DeliveryHeaderCompact(); V22OfflineBanner(); Row(Modifier.fillMaxWidth(), horizontalArrangement=Arrangement.spacedBy(6.dp)){ Button(onClick={ search="" }, Modifier.weight(1f), contentPadding=PaddingValues(vertical=6.dp)){ Text("▦ Categories", fontSize=11.sp, maxLines=1) }; Button(onClick={ tab="Wishlist"; adminMode=false }, Modifier.weight(1f), contentPadding=PaddingValues(vertical=6.dp)){ Text("♥ Wishlist", fontSize=11.sp, maxLines=1) }; Button(onClick={ search="" }, Modifier.weight(1f), contentPadding=PaddingValues(vertical=6.dp)){ Text("% Offers", fontSize=11.sp, maxLines=1) } }; FestivalBanner(db); Row(Modifier.fillMaxWidth(), horizontalArrangement=Arrangement.spacedBy(6.dp), verticalAlignment=Alignment.CenterVertically){ OutlinedTextField(search, { search = it }, label = { Text("Search products") }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(50.dp), singleLine = true); VoiceSearchButton { search = it } }; Row(Modifier.fillMaxWidth(), horizontalArrangement=Arrangement.spacedBy(4.dp)){ listOf("All","Grocery","Personal","Daily","Offers").forEach{ c -> Button(onClick={ search=if(c=="All"||c=="Offers") "" else c }, modifier=Modifier.weight(1f), contentPadding=PaddingValues(horizontal=2.dp, vertical=10.dp), shape=RoundedCornerShape(10.dp)){ Text(c, fontSize=9.sp, maxLines=1) } } }; SaleBanner(); Row(Modifier.fillMaxWidth(), horizontalArrangement=Arrangement.spacedBy(6.dp)){ listOf("STARK10 10% OFF","FREE Delivery 7 km","FIRST50 ₹50 OFF").forEach{ d -> Card(shape=RoundedCornerShape(12.dp), colors=CardDefaults.cardColors(containerColor=Color(0xFFFFF1E6)), modifier=Modifier.weight(1f).clickable{ tab="Cart"; adminMode=false }){ Text(d, fontSize=11.sp, fontWeight=FontWeight.Bold, color=Color(0xFF9A3412), modifier=Modifier.padding(8.dp)) } } }; V18Subscription(db, FirebaseAuth.getInstance().currentUser?.email ?: ""); Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement=Arrangement.spacedBy(6.dp)){ listOf("Popular","Price Low","Price High","Discount","In Stock").forEach{ mode -> Button(onClick={ sortMode=mode }, colors=ButtonDefaults.buttonColors(containerColor=if(sortMode==mode) Color(0xFFFF5A36) else Color(0xFFE2E8F0), contentColor=if(sortMode==mode) Color.White else Color(0xFF1E293B)), contentPadding=PaddingValues(horizontal=10.dp, vertical=5.dp), shape=RoundedCornerShape(50.dp)){ Text(mode, fontSize=11.sp, maxLines=1) } } }; if(recent.isNotEmpty()){ Text("Recently Viewed", fontSize=13.sp, fontWeight=FontWeight.Bold); Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement=Arrangement.spacedBy(6.dp)){ recent.forEach{ rn -> OutlinedButton(onClick={ selectedName=rn; detailQty=1 }, contentPadding=PaddingValues(horizontal=10.dp, vertical=5.dp), shape=RoundedCornerShape(50.dp)){ Text(rn, fontSize=11.sp, maxLines=1) } } } }; if(!productsLoaded){ Row(verticalAlignment=Alignment.CenterVertically, horizontalArrangement=Arrangement.spacedBy(8.dp)){ CircularProgressIndicator(Modifier.size(18.dp)); Text("Loading products...", fontSize=13.sp) } } else if(products.isEmpty()){ Text("No products yet. Please check again soon.", fontSize=13.sp) }; Text("Bestsellers • Products (" + products.size + ")", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.onSurface); if (products.isEmpty()) { Text("No products loaded yet. Please wait, check internet, or Admin add product.", color = Color(0xFF64748B)) }; products.filter { search.isBlank() || it.name.contains(search, true) || it.detail.contains(search, true) || it.category.contains(search, true) }.let{ list -> when(sortMode){ "Price Low" -> list.sortedBy{ it.price }; "Price High" -> list.sortedByDescending{ it.price }; "Discount" -> list.sortedByDescending{ if(it.mrp>it.price) it.mrp-it.price else 0 }; "In Stock" -> list.filter{ it.stock>0 }; else -> list } }.chunked(2).forEach { row -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) { row.forEach { product -> Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), modifier = Modifier.weight(1f).clickable{ selectedName=product.name; detailQty=1; recent=recent+product.name; prefs.edit().putStringSet("recent_set", recent).apply() }) { Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) { ProductPhoto(product.imageUrl, 84, product.imageBase64); Text(product.name, fontSize = 14.sp, maxLines=2, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface); if (product.detail.isNotBlank()) Text(product.detail, color = Color(0xFF64748B)); Text("₹" + product.price, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF10B981)); Text("Stock: " + product.stock); if (product.mrp > product.price) { Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { Text("MRP ₹" + product.mrp, color = Color(0xFF64748B), textDecoration = androidx.compose.ui.text.style.TextDecoration.LineThrough); Text((Math.round((product.mrp - product.price) * 100.0 / product.mrp)).toString() + "% OFF", color = Color.White, fontWeight = FontWeight.ExtraBold, modifier = Modifier.background(Color(0xFF10B981), RoundedCornerShape(50.dp)).padding(horizontal = 8.dp, vertical = 2.dp)) } }; OutlinedButton(onClick={ wishlist=if(product.name in wishlist) wishlist-product.name else wishlist+product.name; prefs.edit().putStringSet("wishlist_set", wishlist).apply() }, modifier=Modifier.fillMaxWidth(), contentPadding=PaddingValues(vertical=2.dp)){ Text(if(product.name in wishlist) "♥ Saved" else "♡ Wishlist", fontSize=11.sp, maxLines=1) }; if((cart[product.name]?:0)>0){ Row(Modifier.fillMaxWidth(), horizontalArrangement=Arrangement.SpaceBetween, verticalAlignment=Alignment.CenterVertically){ OutlinedButton(onClick={ val q=(cart[product.name]?:0)-1; cart=if(q<=0) cart-product.name else cart+(product.name to q) }, contentPadding=PaddingValues(horizontal=8.dp, vertical=2.dp)){ Text("-", maxLines=1) }; Text("Qty "+(cart[product.name]?:0), fontSize=12.sp, fontWeight=FontWeight.Bold, maxLines=1); OutlinedButton(onClick={ cart=cart+(product.name to ((cart[product.name]?:0)+1)) }, contentPadding=PaddingValues(horizontal=8.dp, vertical=2.dp)){ Text("+", maxLines=1) } } }; Button(onClick = { cart = cart + (product.name to ((cart[product.name] ?: 0) + 1)) }, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF5A36))) { Text("Add to Cart") } } } }; if (row.size == 1) Spacer(Modifier.weight(1f)) } }; Spacer(Modifier.height(24.dp)) } } else if (tab == "Wishlist") { Column(Modifier.fillMaxSize().padding(12.dp).verticalScroll(rememberScrollState()), verticalArrangement=Arrangement.spacedBy(8.dp)) { Text("♥ My Wishlist", fontSize=20.sp, fontWeight=FontWeight.ExtraBold); val saved=products.filter{ it.name in wishlist }; if(saved.isEmpty()){ Text("Your wishlist is empty. Tap ♡ Wishlist on any product."); Button(onClick={ tab="Home" }){ Text("Shop Now") } }; saved.forEach{ product -> Card(shape=RoundedCornerShape(14.dp), modifier=Modifier.fillMaxWidth()){ Row(Modifier.padding(10.dp), horizontalArrangement=Arrangement.spacedBy(10.dp), verticalAlignment=Alignment.CenterVertically){ ProductPhoto(product.imageUrl, 64, product.imageBase64); Column(Modifier.weight(1f)){ Text(product.name, fontWeight=FontWeight.Bold, maxLines=2); Text("₹"+product.price, color=Color(0xFF10B981), fontWeight=FontWeight.ExtraBold) }; Column{ Button(onClick={ cart=cart+(product.name to ((cart[product.name]?:0)+1)) }, contentPadding=PaddingValues(horizontal=8.dp, vertical=4.dp)){ Text("Add to Cart", fontSize=11.sp, maxLines=1) }; TextButton(onClick={ wishlist=wishlist-product.name; prefs.edit().putStringSet("wishlist_set", wishlist).apply() }){ Text("Remove", color=Color.Red, fontSize=11.sp, maxLines=1) } } } } } } } else if (tab == "Cart") { val cartTotal = cart.entries.sumOf { (n,q) -> (products.firstOrNull { it.name == n }?.price ?: 0) * q }; Column(Modifier.fillMaxSize().padding(padding).padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) { Text("Your Cart (" + cart.values.sum() + ")", fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.onSurface); if (cart.isEmpty()) { Text("Your cart is empty. Add products from Home."); Button(onClick = { tab = "Home"; adminMode = false }) { Text("Shop Now") } }; cart.entries.forEach { (name, qty) -> val product = products.firstOrNull { it.name == name }; Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), modifier = Modifier.fillMaxWidth()) { Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { if (product != null) ProductPhoto(product.imageUrl, 140, product.imageBase64); Text(name, fontSize = 19.sp, fontWeight = FontWeight.Bold); Text("₹" + (product?.price ?: 0) + " x " + qty + " = ₹" + ((product?.price ?: 0) * qty), fontWeight = FontWeight.ExtraBold, color = Color(0xFF10B981)); if (product != null && product.mrp > product.price) { Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { Text("MRP ₹" + product.mrp, color = Color(0xFF64748B), textDecoration = androidx.compose.ui.text.style.TextDecoration.LineThrough); Text((Math.round((product.mrp - product.price) * 100.0 / product.mrp)).toString() + "% OFF", color = Color.White, fontWeight = FontWeight.ExtraBold, modifier = Modifier.background(Color(0xFF10B981), RoundedCornerShape(50.dp)).padding(horizontal = 8.dp, vertical = 2.dp)) } }; Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { Button(onClick = { cart = if (qty <= 1) cart - name else cart + (name to qty - 1) }) { Text("-") }; Text(qty.toString(), fontSize = 20.sp, fontWeight = FontWeight.Bold); Button(onClick = { cart = cart + (name to qty + 1) }) { Text("+") }; OutlinedButton(onClick = { cart = cart - name }) { Text("Remove") } } } } }; Text("Total: ₹" + cartTotal, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.onSurface); OutlinedTextField(customer, { customer = it }, label = { Text("Your name (required)") }, modifier = Modifier.fillMaxWidth()); OutlinedTextField(address, { address = it }, label = { Text("Delivery address") }, modifier = Modifier.fillMaxWidth()); OutlinedTextField(phone, { phone = it.filter { c -> c.isDigit() }.take(10) }, label = { Text("Phone number") }, modifier = Modifier.fillMaxWidth()); Text("Payment: Cash on Delivery (COD)", fontWeight = FontWeight.Bold); Button(onClick = { if (cart.isEmpty()) { message = "Your cart is empty." } else if (customer.isBlank() || address.isBlank() || phone.isBlank()) { message = "Please enter name, address and phone." } else { db.collection("orders").add(hashMapOf("customer" to customer.trim(), "phone" to phone.trim(), "address" to address.trim(), "payment" to "Cash on Delivery", "items" to cart.toMap(), "total" to cartTotal, "couponCode" to (prefs.getString("coupon", "") ?: ""), "discount" to (when ((prefs.getString("coupon", "") ?: "").uppercase()) { "STARK10" -> cartTotal / 10; "FIRST50" -> if (cartTotal >= 299) 50 else 0; else -> if((prefs.getString("coupon","") ?: "").isNotBlank() && (prefs.getString("coupon","") ?: "").equals(prefs.getString("custom_code","") ?: "", true) && total >= prefs.getInt("custom_min",0)) total * prefs.getInt("custom_percent",0) / 100 else 0 }), "payableTotal" to (cartTotal - (when ((prefs.getString("coupon", "") ?: "").uppercase()) { "STARK10" -> cartTotal / 10; "FIRST50" -> if (cartTotal >= 299) 50 else 0; else -> if((prefs.getString("coupon","") ?: "").isNotBlank() && (prefs.getString("coupon","") ?: "").equals(prefs.getString("custom_code","") ?: "", true) && total >= prefs.getInt("custom_min",0)) total * prefs.getInt("custom_percent",0) / 100 else 0 })), "deliverySlot" to (prefs.getString("slot", "As soon as possible") ?: ""), "status" to "New", "customerUid" to (FirebaseAuth.getInstance().currentUser?.uid ?: ""), "customerEmail" to (FirebaseAuth.getInstance().currentUser?.email ?: ""), "createdAt" to System.currentTimeMillis())).addOnSuccessListener { message = "Order placed successfully."; cart = emptyMap(); tab = "History" }.addOnFailureListener { message = "Order failed: " + (it.message ?: "try again") } } }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF5A36))) { Text("Place Order - COD") }; if (message.isNotBlank()) Text(message); Spacer(Modifier.height(24.dp)) } } else if (tab == "History") { Column(Modifier.fillMaxSize().padding(padding).padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) { Text("Order History", fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.onSurface); CustomerDeliveryCard(db, FirebaseAuth.getInstance().currentUser?.email ?: ""); V14HistoryExtras(db, FirebaseAuth.getInstance().currentUser?.email ?: ""); HistoryScreen(db, FirebaseAuth.getInstance().currentUser?.email ?: "") { d -> val itemsMap = d["items"] as? Map<*, *>; itemsMap?.forEach { (k,v) -> val q = (v as? Number)?.toInt() ?: v.toString().toIntOrNull() ?: 0; if (q > 0) cart = cart + (k.toString() to ((cart[k.toString()] ?: 0) + q)) }; tab = "Cart"; adminMode = false }; Spacer(Modifier.height(24.dp)) } } else LazyColumn(
                Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Spacer(Modifier.height(4.dp))
                    Text(message, color = Color(0xFF647267), fontSize = 13.sp)
                }

                if (adminMode && isAdmin) {
item { Column(verticalArrangement = Arrangement.spacedBy(10.dp)) { Text("Admin Panel", fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF4F46E5)); Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) { listOf("Add" to "Add Product", "Products" to "Products", "Orders" to "Orders", "Records" to "Records/Users").forEach { (k,label) -> if (adminSection == k) Button(onClick = { adminSection = k }) { Text(label, maxLines=1, fontSize=12.sp) } else OutlinedButton(onClick = { adminSection = k }) { Text(label, maxLines=1, fontSize=12.sp) } } };  } }
if (adminSection == "Add") {
                    item {
                        Card(shape = RoundedCornerShape(16.dp)) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                                Text("Add Product (Cloud)", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                                OutlinedTextField(newName, { newName = it }, label = { Text("Product name") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                                OutlinedTextField(newPrice, { newPrice = it }, label = { Text("Price (₹)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
OutlinedTextField(newMrp, { newMrp = it }, label = { Text("MRP (optional)") }, modifier = Modifier.fillMaxWidth())
                                OutlinedTextField(newDetail, { newDetail = it }, label = { Text("Short description") }, modifier = Modifier.fillMaxWidth(), singleLine = true)

 OutlinedTextField(newImageUrl, { newImageUrl = it }, label = { Text("Product photo URL (optional)") }, modifier = Modifier.fillMaxWidth()); OutlinedTextField(newStock, { newStock = it.filter { c -> c.isDigit() } }, label = { Text("Stock quantity") }, modifier = Modifier.fillMaxWidth(), singleLine = true); OutlinedTextField(newCategory, { newCategory = it }, label = { Text("Category (Grocery / Personal / Daily)") }, modifier = Modifier.fillMaxWidth(), singleLine = true); OutlinedTextField(newVideoUrl, { newVideoUrl = it }, label = { Text("Product video URL (optional)") }, modifier = Modifier.fillMaxWidth())
 if (newImageUrl.isNotBlank() || newImageBase64.isNotBlank()) ProductPhoto(newImageUrl, 120, newImageBase64)
 OutlinedButton(onClick = { imagePicker.launch("image/*") }, enabled = !uploadingImage, modifier = Modifier.fillMaxWidth()) { Text(if (uploadingImage) "Uploading photo..." else "Pick Photo") }
 Text("Pick a photo from your gallery, or paste a photo URL above.", style = MaterialTheme.typography.bodySmall)
                                Button(onClick = {
                                    val price = newPrice.toIntOrNull()
                                    if (newName.isNotBlank() && price != null && price > 0) {
                                        db.collection("products").document(editingId ?: db.collection("products").document().id).set(
                                            hashMapOf(
                                                "name" to newName.trim(),
                                                "price" to price, "mrp" to (newMrp.toLongOrNull() ?: 0L),
                                                "description" to newDetail.trim().ifBlank { "Available in shop" }, "imageUrl" to newImageUrl.trim(), "videoUrl" to newVideoUrl.trim(), "imageBase64" to newImageBase64,
                                                "stock" to (newStock.toIntOrNull() ?: 10), "category" to newCategory.trim()
                                            )
                                        ).addOnSuccessListener {
                                            editingId=null; newName = ""; newPrice = ""; newDetail = ""; newImageUrl = ""
                                            logActivity(db, FirebaseAuth.getInstance().currentUser?.email ?: "", "Product Added", newName); message = "Product saved to Firestore!"
                                        }.addOnFailureListener { e ->
                                            message = "Add failed: ${e.message}"
                                        }
                                    } else {
                                        message = "Enter a valid product name and price."
                                    }
                                }, modifier = Modifier.fillMaxWidth()) {
                                    Text(if(editingId!=null) "UPDATE PRODUCT" else "ADD PRODUCT", maxLines=1)
                                }
                            }
                        }
                    }

}
if (adminSection == "Products") {
                    item { Text("All Products (${products.size})", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Forest) }
                    items(products, key = { it.id }) { product ->
                        Row(
                            Modifier.fillMaxWidth().background(Color.White, RoundedCornerShape(12.dp)).padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            ProductPhoto(product.imageUrl, 72, product.imageBase64); Spacer(Modifier.width(10.dp)); Column(Modifier.weight(1f)) {
                                Text(product.name, fontWeight = FontWeight.Bold)
                                Text("₹${product.price} • Stock ${product.stock}" + if(product.category.isNotBlank()) " • "+product.category else "", color = Forest, fontSize=12.sp, maxLines=1)
                            }
                            Column{ Row{ TextButton(onClick={ editingId=product.id; newName=product.name; newPrice=product.price.toString(); newMrp=if(product.mrp>0) product.mrp.toString() else ""; newDetail=product.detail; newStock=product.stock.toString(); newCategory=product.category; newImageUrl=product.imageUrl; newVideoUrl=product.videoUrl; adminSection="Add" }){ Text("EDIT", maxLines=1, fontSize=12.sp) }; TextButton(onClick={ db.collection("products").document(product.id).update("stock", maxOf(0, product.stock-1)) }){ Text("Stock-", maxLines=1, fontSize=11.sp) }; TextButton(onClick={ db.collection("products").document(product.id).update("stock", product.stock+1) }){ Text("Stock+", maxLines=1, fontSize=11.sp) } }; TextButton(onClick = {
                                db.collection("products").document(product.id).delete()
                                    .addOnSuccessListener { message = "Deleted ${product.name}." }
                                    .addOnFailureListener { e -> message = "Delete failed: ${e.message}" }
                            }) {
                                Text("DELETE", color = Color.Red, maxLines=1, fontSize=12.sp) }
                            }
                        }
                    }

}
if (adminSection == "Orders") { item { Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) { listOf("New", "Accepted", "Cancelled", "Delivered").forEach { s -> if (orderSection == s) Button(onClick = { orderSection = s }) { Text(s) } else OutlinedButton(onClick = { orderSection = s }) { Text(s) } } } }; 
                    item {
                        Spacer(Modifier.height(6.dp))
                        Text("Customer Orders (${orders.size})", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Forest)
                    }
                    items(orders, key = { it.id }) { order ->
                        Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("${order.customer} · ₹${order.total} (${order.status})"); if (order.payableTotal > 0) Text("Payable: ₹${order.payableTotal}" + if (order.couponCode.isNotBlank()) " Coupon: ${order.couponCode} Discount: ₹${order.discount}" else "", fontWeight = FontWeight.Bold, color = Forest)
 AdminLocationInfo(order.id)
                                Text("Phone: ${order.phone}", fontSize = 12.sp)
                                Text("Address: ${order.address}", fontSize = 12.sp)
                                Text("Items: ${order.itemsText}", fontSize = 12.sp, color = Color.DarkGray)
                                Text("Payment: ${order.payment}", fontSize = 12.sp, color = Color.Gray)
                                Column(verticalArrangement=Arrangement.spacedBy(2.dp)){ Row(Modifier.fillMaxWidth(), horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                                    TextButton(onClick = {
                                        db.collection("orders").document(order.id).update(mapOf("status" to "Accepted", "statusHistory" to com.google.firebase.firestore.FieldValue.arrayUnion(mapOf("status" to "Accepted", "time" to System.currentTimeMillis())))).addOnSuccessListener { logActivity(db, FirebaseAuth.getInstance().currentUser?.email ?: "", "Order Accepted", order.id) }
                                            .addOnFailureListener { e -> message = "Update failed: ${e.message}" }
                                    }, modifier=Modifier.weight(1f)) { Text("ACCEPT", maxLines=1) }
                                    TextButton(onClick = {
                                        db.collection("orders").document(order.id).update(mapOf("status" to "Delivered", "statusHistory" to com.google.firebase.firestore.FieldValue.arrayUnion(mapOf("status" to "Delivered", "time" to System.currentTimeMillis())))).addOnSuccessListener { logActivity(db, FirebaseAuth.getInstance().currentUser?.email ?: "", "Order Delivered", order.id) }
                                            .addOnFailureListener { e -> message = "Update failed: ${e.message}" }
                                    }, modifier=Modifier.weight(1f)) { Text("DELIVERED", maxLines=1) } }; Row(Modifier.fillMaxWidth(), horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                                    TextButton(onClick = {
                                        db.collection("orders").document(order.id).update(mapOf("status" to "Rejected", "statusHistory" to com.google.firebase.firestore.FieldValue.arrayUnion(mapOf("status" to "Rejected", "time" to System.currentTimeMillis())))).addOnSuccessListener { logActivity(db, FirebaseAuth.getInstance().currentUser?.email ?: "", "Order Rejected", order.id) }
                                            .addOnFailureListener { e -> message = "Update failed: ${e.message}" }
                                    }, modifier=Modifier.weight(1f)) { Text("REJECT", color = Color.Red, maxLines=1) }; Box(Modifier.weight(1f)){ DeleteOrderButton(db, order.id, FirebaseAuth.getInstance().currentUser?.email ?: "") { message = it } } }; if (order.status == "Accepted") Card(shape=RoundedCornerShape(12.dp), colors=CardDefaults.cardColors(containerColor=Color(0xFFECFDF5)), modifier=Modifier.fillMaxWidth()){ Column(Modifier.padding(8.dp)){ Text("Share delivery location with this customer only", fontSize=12.sp, fontWeight=FontWeight.Bold, maxLines=1); OrderShareToggle(db, order.id) } }
                                }
                            }
                        }
                    }
                } else {
                    


}
if (tab == "History") { item { Column(verticalArrangement = Arrangement.spacedBy(10.dp)) { CustomerDeliveryCard(db, FirebaseAuth.getInstance().currentUser?.email ?: ""); HistoryScreen(db, FirebaseAuth.getInstance().currentUser?.email ?: "") { d -> val items=d["items"] as? Map<*,*>; items?.forEach{(k,v)->cart=cart+(k.toString() to ((cart[k.toString()]?:0)+((v as? Number)?.toInt()?:1)))}; tab="Cart" }; if (isAdmin) { Button(onClick = { showRecords = !showRecords }, Modifier.fillMaxWidth()) { Text("Your Record") }; if (showRecords) RecordsScreen(db, FirebaseAuth.getInstance().currentUser?.email ?: "") } } } } }
if (tab == "Referral") { item { ReferralsScreen(db, FirebaseAuth.getInstance().currentUser?.uid ?: "", FirebaseAuth.getInstance().currentUser?.email ?: "") } }
if (tab == "Settings") { item { Column(verticalArrangement = Arrangement.spacedBy(12.dp)) { SettingsScreen(FirebaseAuth.getInstance().currentUser?.email ?: "", dark, { dark = it; prefs.edit().putBoolean("dark", it).apply() }, { FirebaseAuth.getInstance().signOut() }); V14SettingsExtras(db, FirebaseAuth.getInstance().currentUser?.email ?: ""); V21SettingsLegal(db, FirebaseAuth.getInstance().currentUser?.email ?: "") } } }
if (tab == "Admin" && isAdmin && adminSection == "Records") { item { Column(verticalArrangement = Arrangement.spacedBy(10.dp)) { V14AdminExtras(db); V20CouponEditor(db); UsersDashboard(db); RecordsScreen(db, FirebaseAuth.getInstance().currentUser?.email ?: "") } }
if (tab == "Home") {
item { HomeHeader(cart.values.sum()) { tab = "Cart"; adminMode = false } }; item { FestivalBanner(db); VoiceSearchButton { search = it } }; item { OutlinedTextField(search, { search = it }, label = { Text("Search products") }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(50)) }; item { SaleBanner() }; item { CategoryTiles { search = if (it == "Offers") "" else it } };  item { Text("Shop essentials", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Forest) }
                    if (products.isEmpty()) {
                        item { Text("No products available right now.", color = Color.Gray) }
                    }
                    items(products, key = { it.id }) { product ->
                        Card(shape = RoundedCornerShape(15.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                            Row(
                                Modifier.fillMaxWidth().padding(15.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                ProductPhoto(product.imageUrl, 72, product.imageBase64); Spacer(Modifier.width(10.dp)); Column(Modifier.weight(1f)) {
                                    Text(product.name, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                                    Text(product.detail, color = Color.Gray, fontSize = 12.sp)
                                    Text("₹${product.price}", color = Forest, fontWeight = FontWeight.Bold); Text("Stock: ${product.stock}"); if (product.stock in 1..5) Text("Low Stock - Hurry!", color = Color.Red, fontWeight = FontWeight.ExtraBold); if (product.stock <= 0) Text("Out of Stock", color = Color.Red, fontWeight = FontWeight.ExtraBold); if (product.videoUrl.isNotBlank()) { val vctx = LocalContext.current; OutlinedButton(onClick = { vctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(product.videoUrl))) }) { Text("Watch Video") } }; Button(onClick = { cart = cart + (product.name to ((cart[product.name] ?: 0) + 1)) }) { Text("Add to Cart") }
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    TextButton(onClick = {
                                        val n = (cart[product.name] ?: 0) - 1
                                        cart = if (n <= 0) cart - product.name else cart + (product.name to n)
                                    }) { Text("−") }
                                    Text("${cart[product.name] ?: 0}", fontWeight = FontWeight.Bold)
                                    TextButton(onClick = {
                                        cart = cart + (product.name to ((cart[product.name] ?: 0) + 1))
                                    }) { Text("+") }
                                }
                            }
                        }
                    }
 }; if (tab == "Cart") {
                    item {
                        Card(shape = RoundedCornerShape(16.dp)) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Cart", fontSize = 24.sp, fontWeight = FontWeight.ExtraBold); if (cart.isEmpty()) Text("Your cart is empty. Add products from Home."); Button(onClick = { tab = "Home"; adminMode = false }) { Text("Shop Now") }; cart.entries.forEach { (name, qty) -> val prod = products.firstOrNull { it.name == name }; Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Text(name, fontWeight = FontWeight.Bold); Text("₹${prod?.price ?: 0} x $qty = ₹${(prod?.price ?: 0) * qty}") }; OutlinedButton(onClick = { val q = qty - 1; cart = if (q <= 0) cart - name else cart + (name to q) }) { Text("-") }; Text(" $qty ", fontWeight = FontWeight.Bold); OutlinedButton(onClick = { cart = cart + (name to qty + 1) }) { Text("+") } } }; Text("Delivery within 7 km", fontWeight = FontWeight.Bold); Text("Your order", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                                BillDetailsCard(total); V14CartExtras(db, total); Text("Items: ${cart.values.sum()}   ·   Total: ₹$total", fontWeight = FontWeight.Bold)
                                OutlinedTextField(customer, { customer = it }, label = { Text("Your name (required)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                                OutlinedTextField(phone, { phone = it }, label = { Text("Phone number") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                                OutlinedTextField(address, { address = it }, label = { Text("Delivery address") }, modifier = Modifier.fillMaxWidth(), minLines = 2)
                                Text("Payment method", fontWeight = FontWeight.Bold)
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    RadioButton(payment == "Cash on Delivery", { payment = "Cash on Delivery" })
                                    Text("Cash on Delivery", fontSize = 12.sp)
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    RadioButton(payment == "UPI", { payment = "UPI" })
                                    Text("UPI (Coming soon)", fontSize = 12.sp)
                                }
                                Button(onClick = {
                                    if (cart.isEmpty() || customer.isBlank() || phone.length < 10 || address.isBlank()) {
                                        message = "Add items and enter your name, valid 10-digit phone and address."
                                    } else if (payment == "UPI") {
                                        message = "UPI online verification is not connected yet. Please choose Cash on Delivery."
                                    } else {
                                        db.collection("orders")
                                            .add(
                                                hashMapOf(
                                                    "customer" to customer.trim(),
                                                    "phone" to phone.trim(),
                                                    "address" to address.trim(),
                                                    "payment" to payment,
                                                    "items" to cart.toMap(),
                                                    "total" to total, "couponCode" to (prefs.getString("coupon", "") ?: ""), "discount" to (when ((prefs.getString("coupon", "") ?: "").uppercase()) { "STARK10" -> total / 10; "FIRST50" -> if (total >= 299) 50 else 0; else -> if((prefs.getString("coupon","") ?: "").isNotBlank() && (prefs.getString("coupon","") ?: "").equals(prefs.getString("custom_code","") ?: "", true) && total >= prefs.getInt("custom_min",0)) total * prefs.getInt("custom_percent",0) / 100 else 0 }), "payableTotal" to (total - (when ((prefs.getString("coupon", "") ?: "").uppercase()) { "STARK10" -> total / 10; "FIRST50" -> if (total >= 299) 50 else 0; else -> if((prefs.getString("coupon","") ?: "").isNotBlank() && (prefs.getString("coupon","") ?: "").equals(prefs.getString("custom_code","") ?: "", true) && total >= prefs.getInt("custom_min",0)) total * prefs.getInt("custom_percent",0) / 100 else 0 })), "deliverySlot" to (prefs.getString("slot", "As soon as possible") ?: ""),
                                                    "status" to "New",
 "customerUid" to (FirebaseAuth.getInstance().currentUser?.uid ?: ""),
 "customerEmail" to (FirebaseAuth.getInstance().currentUser?.email ?: ""),
 "statusHistory" to listOf(mapOf("status" to "New", "time" to System.currentTimeMillis())),
                                                    "createdAt" to System.currentTimeMillis()
                                                )
                                            )
                                            .addOnSuccessListener {
                                                message = "Order placed successfully! ID: ${it.id}"
                                                cart = emptyMap(); tab = "History"
                                                customer = ""
                                                phone = ""
                                                address = ""
                                            }
                                            .addOnFailureListener { error ->
                                                message = "Order failed: ${error.message}"
                                            }
                                    }
                                }, modifier = Modifier.fillMaxWidth()) {
                                    Text("PLACE ORDER")
                                }
                                Text(
                                    "Cash on Delivery orders are sent directly to the shop. UPI verification is not connected yet.",
                                    fontSize = 11.sp,
                                    color = Color.Gray
                                )
                            }
                        }
                    }
                }
                }; if (tab == "Home") { ; item { Spacer(Modifier.height(22.dp)) } }
        }
    }
)
  }
}
}
