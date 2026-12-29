package com.ytstudio.privatechat

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val Pink = Color(0xFFE85D9E)
private val PalePink = Color(0xFFFFF0F6)
private val Ink = Color(0xFF492638)

data class ChatMessage(
    val id: String = "",
    val senderUid: String = "",
    val text: String = "",
    val sentAt: Long = 0L,
    val readBy: List<String> = emptyList()
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        FirebaseApp.initializeApp(this)
        setContent { YTStudioApp() }
    }
}

@Composable
fun YTStudioApp() {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var signedIn by remember { mutableStateOf(FirebaseAuth.getInstance().currentUser != null) }
    var error by remember { mutableStateOf("") }

    MaterialTheme(colorScheme = lightColorScheme(
        primary = Pink, background = PalePink, surface = Color.White,
        onPrimary = Color.White, onBackground = Ink, onSurface = Ink
    )) {
        if (signedIn) ChatScreen(onSignOut = {
            FirebaseAuth.getInstance().signOut()
            signedIn = false
        }) else {
            Column(
                Modifier.fillMaxSize().background(PalePink).padding(24.dp),
                verticalArrangement = Arrangement.Center
            ) {
                Text("YT studio ♡", fontSize = 34.sp, fontWeight = FontWeight.Bold, color = Pink)
                Text("A private space for two", color = Ink, modifier = Modifier.padding(bottom = 24.dp))
                OutlinedTextField(email, { email = it }, label = { Text("Email") }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(password, { password = it }, label = { Text("Password") }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(14.dp))
                Button(onClick = {
                    error = ""
                    if (email.isBlank() || password.length < 6) {
                        error = "Enter a valid email and password (6+ characters)."
                    } else {
                        val auth = FirebaseAuth.getInstance()
                        auth.signInWithEmailAndPassword(email.trim(), password)
                            .addOnSuccessListener { signedIn = true }
                            .addOnFailureListener { e ->
                                // First-time users can create an account with the same button.
                                auth.createUserWithEmailAndPassword(email.trim(), password)
                                    .addOnSuccessListener { signedIn = true }
                                    .addOnFailureListener { error = e.localizedMessage ?: "Login failed" }
                            }
                    }
                }, modifier = Modifier.fillMaxWidth()) { Text("Sign in / Create account") }
                if (error.isNotBlank()) Text(error, color = Color.Red, modifier = Modifier.padding(top = 8.dp))
                Text("Create exactly two accounts, then allow their UIDs in Firestore rules.", fontSize = 12.sp, color = Ink, modifier = Modifier.padding(top = 16.dp))
            }
        }
    }
}

@Composable
fun ChatScreen(onSignOut: () -> Unit) {
    val auth = FirebaseAuth.getInstance()
    val db = FirebaseFirestore.getInstance()
    val uid = auth.currentUser?.uid ?: ""
    var draft by remember { mutableStateOf("") }
    var messages by remember { mutableStateOf(listOf<ChatMessage>()) }
    var status by remember { mutableStateOf("Connected") }

    DisposableEffect(uid) {
        val registration = db.collection("rooms").document("private-room")
            .collection("messages").orderBy("sentAt", Query.Direction.ASCENDING)
            .limit(300).addSnapshotListener { snapshot, e ->
                if (e != null) { status = "Connection issue"; return@addSnapshotListener }
                messages = snapshot?.documents?.mapNotNull { doc ->
                    doc.toObject(ChatMessage::class.java)?.copy(id = doc.id)
                } ?: emptyList()
                // Mark messages from the other participant as read.
                snapshot?.documents?.filter { it.getString("senderUid") != uid }?.forEach { doc ->
                    db.collection("rooms").document("private-room")
                        .collection("messages").document(doc.id)
                        .update("readBy", com.google.firebase.firestore.FieldValue.arrayUnion(uid))
                }
            }
        onDispose { registration.remove() }
    }

    Column(Modifier.fillMaxSize().background(PalePink)) {
        Row(
            Modifier.fillMaxWidth().background(Color.White).padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text("YT studio ♡", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Pink)
                Text(status, fontSize = 12.sp, color = Ink)
            }
            TextButton(onClick = onSignOut) { Text("Log out", color = Pink) }
        }
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp),
            reverseLayout = false,
            contentPadding = PaddingValues(vertical = 12.dp)
        ) {
            items(messages, key = { it.id }) { msg ->
                val mine = msg.senderUid == uid
                Row(Modifier.fillMaxWidth(), horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start) {
                    Column(
                        Modifier.padding(vertical = 4.dp)
                            .widthIn(max = 290.dp)
                            .background(if (mine) Color(0xFFFFC8DF) else Color.White, RoundedCornerShape(18.dp))
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Text(msg.text, color = Ink, fontSize = 16.sp)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(msg.sentAt)), fontSize = 10.sp, color = Ink.copy(alpha = .65f))
                            if (mine) Text(if (msg.readBy.size > 1) "  ✓✓" else "  ✓", fontSize = 11.sp, color = Pink)
                        }
                    }
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().background(Color.White).padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = draft, onValueChange = { draft = it },
                modifier = Modifier.weight(1f), placeholder = { Text("Message…") },
                shape = RoundedCornerShape(24.dp), maxLines = 4
            )
            IconButton(onClick = {
                val text = draft.trim()
                if (text.isNotEmpty() && uid.isNotEmpty()) {
                    draft = ""
                    val data = hashMapOf(
                        "senderUid" to uid,
                        "text" to text,
                        "sentAt" to System.currentTimeMillis(),
                        "readBy" to listOf(uid)
                    )
                    db.collection("rooms").document("private-room")
                        .collection("messages").add(data)
                        .addOnFailureListener { status = "Message not sent" }
                }
            }) { Icon(Icons.Default.Send, contentDescription = "Send", tint = Pink) }
        }
    }
}
