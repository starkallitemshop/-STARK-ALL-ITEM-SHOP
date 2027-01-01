package com.stark.allitemshop
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.delay
fun logActivity(db:FirebaseFirestore,admin:String,action:String,details:String){db.collection("activity_log").add(mapOf("adminEmail" to admin,"action" to action,"details" to details,"time" to System.currentTimeMillis()))}
fun referralCodeFor(uid:String,email:String):String{val base=if(uid.isNotBlank())uid else email.hashCode().toString();return "STARK-"+base.filter{it.isLetterOrDigit()}.take(6).uppercase()}
@Composable fun SaleBanner(){Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color(0xFFD32F2F)).padding(16.dp),horizontalAlignment=Alignment.CenterHorizontally){Image(painterResource(R.drawable.stark_logo),"STARK logo",Modifier.size(84.dp).clip(RoundedCornerShape(16.dp)));Text("STARK",color=Color.White,fontSize=30.sp,fontWeight=FontWeight.ExtraBold);Text("70% SALE",color=Color.Yellow,fontSize=44.sp,fontWeight=FontWeight.ExtraBold,textAlign=TextAlign.Center);Text("7 km er moddhe delivery • Delivery within 7 km",color=Color.White,fontWeight=FontWeight.Bold,textAlign=TextAlign.Center)}}
@Composable fun ReferralSection(db:FirebaseFirestore,uid:String,email:String){val code=referralCodeFor(uid,email);val ctx=LocalContext.current;var mine by remember{mutableStateOf<List<Pair<String,Map<String,Any?>>>>(emptyList())}
DisposableEffect(code){val r=db.collection("referrals").whereEqualTo("referrerCode",code).addSnapshotListener{s,_ ->mine=s?.documents?.map{it.id to (it.data?:emptyMap())}?:emptyList()};onDispose{r.remove()}}
Card(Modifier.fillMaxWidth()){Column(Modifier.padding(14.dp)){Text("My Referrals",style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold);Text("Your referral code: $code");Button(onClick={val link="https://github.com/starkallitemshop/-STARK-ALL-ITEM-SHOP/releases/download/v3-product-photo/STARK-ALL-ITEM-SHOP-debug.apk";val i=Intent(Intent.ACTION_SEND).apply{type="text/plain";putExtra(Intent.EXTRA_TEXT,"Download STARK app: $link Use my referral code: $code")};ctx.startActivity(Intent.createChooser(i,"Share STARK"))},Modifier.fillMaxWidth()){Text("Share app + referral code")}
if(mine.isEmpty())Text("No referrals yet.") else mine.forEach{(_,d)->Text("• ${d["newUserEmail"]?:""} — ${d["status"]?:"Pending"} — Gift: ${d["gift"]?:""}")}}}}
@Composable fun DeleteOrderButton(db:FirebaseFirestore,orderId:String,adminEmail:String,onMessage:(String)->Unit){
 var show by remember{mutableStateOf(false)}
 OutlinedButton(onClick={show=true}){Text("DELETE")}
 if(show){AlertDialog(onDismissRequest={show=false},title={Text("Delete order?")},text={Text("Order will be copied to deleted_orders record, then removed.")},confirmButton={Button(onClick={show=false;val ref=db.collection("orders").document(orderId);ref.get().addOnSuccessListener{doc->val data=(doc.data?:emptyMap()).toMutableMap();data["originalId"]=orderId;data["deletedAt"]=System.currentTimeMillis();data["deletedBy"]=adminEmail;db.collection("deleted_orders").add(data).addOnSuccessListener{ref.delete().addOnSuccessListener{logActivity(db,adminEmail,"Order Deleted",orderId);onMessage("Order deleted and saved in Records.")}.addOnFailureListener{onMessage("Delete failed")}}.addOnFailureListener{onMessage("Record save failed")}}.addOnFailureListener{onMessage("Load failed")}}){Text("Delete")}},dismissButton={TextButton(onClick={show=false}){Text("Cancel")}})}
}
fun recordLine(id:String,d:Map<String,Any?>):String{val cust=d["customerEmail"]?:d["email"]?:d["customer"]?:"";val item=d["itemsText"]?:d["items"]?:d["item"]?:"";val total=d["total"]?:"";val st=d["status"]?:"";val date=d["createdAt"]?:d["date"]?:d["time"]?:d["deletedAt"]?:"";val loc=d["location"]?:d["address"]?:"";val hist=d["statusHistory"]?:"";return "#$id | $cust | $item | ₹$total | $st | $date | $loc | History: $hist"}
@Composable fun AdminRecordsSection(db:FirebaseFirestore,adminEmail:String){var orders by remember{mutableStateOf<List<Pair<String,Map<String,Any?>>>>(emptyList())};var deleted by remember{mutableStateOf<List<Pair<String,Map<String,Any?>>>>(emptyList())};var logs by remember{mutableStateOf<List<Pair<String,Map<String,Any?>>>>(emptyList())};var refs by remember{mutableStateOf<List<Pair<String,Map<String,Any?>>>>(emptyList())};var gifts by remember{mutableStateOf<Map<String,String>>(emptyMap())}
DisposableEffect(Unit){
val r1=db.collection("orders").addSnapshotListener{s,_ ->orders=s?.documents?.map{it.id to (it.data?:emptyMap())}?:emptyList()}
val r2=db.collection("deleted_orders").addSnapshotListener{s,_ ->deleted=s?.documents?.map{it.id to (it.data?:emptyMap())}?:emptyList()}
val r3=db.collection("activity_log").addSnapshotListener{s,_ ->logs=(s?.documents?.map{it.id to (it.data?:emptyMap())}?:emptyList()).sortedByDescending{(it.second["time"] as? Number)?.toLong()?:0}.take(50)}
val r4=db.collection("referrals").addSnapshotListener{s,_ ->refs=s?.documents?.map{it.id to (it.data?:emptyMap())}?:emptyList()}
onDispose{r1.remove();r2.remove();r3.remove();r4.remove()}}
Card(Modifier.fillMaxWidth()){Column(Modifier.padding(14.dp)){Text("Records / Sob Record",style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold);Text("All Orders (${orders.size})",fontWeight=FontWeight.Bold);orders.forEach{(id,d)->Text(recordLine(id,d))};Spacer(Modifier.height(10.dp));Text("Deleted Orders (${deleted.size})",fontWeight=FontWeight.Bold);deleted.forEach{(id,d)->Text(recordLine(id,d)+" | DeletedBy: ${d["deletedBy"]?:""}")};Spacer(Modifier.height(10.dp))
Text("Referrals (${refs.size})",fontWeight=FontWeight.Bold);refs.forEach{(id,d)->Text("${d["referrerCode"]?:""} -> ${d["newUserEmail"]?:""} | ${d["status"]?:"Pending"} | ${d["time"]?:""}");OutlinedTextField(gifts[id]?:(d["gift"]?.toString()?:""),{gifts=gifts+(id to it)},label={Text("Gift")},modifier=Modifier.fillMaxWidth());Button(onClick={val g=gifts[id]?:(d["gift"]?.toString()?:"");db.collection("referrals").document(id).update(mapOf("gift" to g,"status" to "Gift Given","giftGivenAt" to System.currentTimeMillis()));logActivity(db,adminEmail,"Referral Gift Given","$id $g")},Modifier.fillMaxWidth()){Text("Mark Gift Given")}};Spacer(Modifier.height(10.dp))
Text("Recent Activity Log",fontWeight=FontWeight.Bold);logs.forEach{(_,d)->Text("${d["time"]?:""} | ${d["adminEmail"]?:""} | ${d["action"]?:""} | ${d["details"]?:""}")}}}
}
@Composable fun SplashScreen(){var start by remember{mutableStateOf(false)};LaunchedEffect(Unit){start=true};val a by animateFloatAsState(if(start)1f else 0f,tween(1400),label="splash");val sc by animateFloatAsState(if(start)1f else 0.6f,tween(1400),label="scale");Box(Modifier.fillMaxSize().background(Color(0xFF111111)),contentAlignment=Alignment.Center){Column(horizontalAlignment=Alignment.CenterHorizontally,modifier=Modifier.graphicsLayer{alpha=a;scaleX=sc;scaleY=sc}){Image(painterResource(R.drawable.stark_logo),"STARK",Modifier.size(150.dp).clip(RoundedCornerShape(24.dp)));Text("STARK",color=Color.White,fontSize=42.sp,fontWeight=FontWeight.ExtraBold);Text("70% SALE",color=Color.Yellow,fontWeight=FontWeight.Bold)}}}
@Composable fun ContactUsSection(){val ctx=LocalContext.current;Card(Modifier.fillMaxWidth()){Column(Modifier.padding(14.dp)){Text("Contact Us",style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold);Text("Phone / WhatsApp: 7001860036");Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(10.dp)){Button(onClick={ctx.startActivity(Intent(Intent.ACTION_DIAL,Uri.parse("tel:7001860036")))},Modifier.weight(1f)){Text("Call")};Button(onClick={ctx.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse("https://wa.me/917001860036")))},Modifier.weight(1f)){Text("WhatsApp")}};CustomerCareSection()}}}
@Composable fun DisclaimerSection(){Card(Modifier.fillMaxWidth()){Column(Modifier.padding(14.dp)){Text("Disclaimer",style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.Bold);Text("Prices, offers and stock may change without notice and are subject to availability. Delivery is available within 7 km (7 km er moddhe delivery). Cash on Delivery (COD) is available where shown. For any issue with an order, please contact us on 7001860036.",style=MaterialTheme.typography.bodySmall)}}}
