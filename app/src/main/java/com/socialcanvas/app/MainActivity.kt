package com.socialcanvas.app

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.facebook.AccessToken
import com.facebook.CallbackManager
import com.facebook.FacebookCallback
import com.facebook.FacebookException
import com.facebook.GraphRequest
import com.facebook.login.LoginManager
import com.facebook.login.LoginBehavior
import com.facebook.login.LoginResult
import org.json.JSONObject

private val Accent = Color(0xFF5865E8)
private val Ink = Color(0xFF182033)
private val Muted = Color(0xFF788196)
private val Canvas = Color(0xFFF4F6FA)

class MainActivity : ComponentActivity() {
    private val callbackManager = CallbackManager.Factory.create()
    private var signedIn by mutableStateOf(false)
    private var displayName by mutableStateOf("")
    private var email by mutableStateOf("")
    private var userId by mutableStateOf("")
    private var picture by mutableStateOf("")
    private var status by mutableStateOf("اربط حساب Facebook لعرض البيانات المتاحة رسمياً.")
    private var posts by mutableStateOf<List<SocialPost>>(emptyList())
    private var sectionRecords by mutableStateOf<List<JSONObject>>(emptyList())
    private var activeSection by mutableStateOf(MetaGraphData.Section.POSTS)
    private var nextCursor by mutableStateOf<String?>(null)
    private var pendingSection by mutableStateOf<MetaGraphData.Section?>(null)
    private var capturedNotifications by mutableStateOf<List<CapturedNotification>>(emptyList())
    private var notificationAccess by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        LoginManager.getInstance().registerCallback(callbackManager, object : FacebookCallback<LoginResult> {
            override fun onSuccess(result: LoginResult) {
                signedIn = true
                status = "تم تسجيل الدخول. جارٍ تحميل الملف الشخصي..."
                loadProfile(result.accessToken)
                pendingSection?.let { section -> pendingSection = null; loadSection(section) }
            }
            override fun onCancel() { status = "أُلغيت عملية تسجيل الدخول." }
            override fun onError(error: FacebookException) { status = "فشل تسجيل الدخول: ${error.localizedMessage}" }
        })
        refreshCapturedNotifications()
        AccessToken.getCurrentAccessToken()?.let {
            signedIn = true
            loadProfile(it)
        }
        setContent {
            MaterialTheme(colorScheme = lightColorScheme(primary = Accent, background = Canvas, surface = Color.White, onSurface = Ink)) {
                SocialCanvasScreen(
                    signedIn, displayName, email, userId, picture, status, posts,
                    onLogin = { login() },
                    onLogout = {
                        LoginManager.getInstance().logOut()
                        signedIn = false; displayName = ""; email = ""; userId = ""; picture = ""; posts = emptyList()
                        status = "تم تسجيل الخروج."
                    },
                    onLoadPosts = { requestSection("المنشورات") },
                    sectionRecords = sectionRecords,
                    activeSection = activeSection,
                    hasMore = !nextCursor.isNullOrBlank(),
                    onLoadSection = { title -> requestSection(title) },
                    onLoadMore = { loadSection(activeSection, nextCursor) },
                    onOpen = { open("https://www.facebook.com/") },
                    onRegister = { open("https://www.facebook.com/reg/") },
                    onMessenger = { open("https://www.messenger.com/") },
                    notifications = capturedNotifications,
                    notificationAccess = notificationAccess,
                    onNotificationSettings = { startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) },
                    onShare = { share(it) }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        refreshCapturedNotifications()
    }

    private fun refreshCapturedNotifications() {
        val enabled = Settings.Secure.getString(contentResolver, "enabled_notification_listeners").orEmpty()
        notificationAccess = enabled.contains(packageName)
        capturedNotifications = NotificationCaptureStore.read(this)
    }

    private fun login() {
        val appId = getString(R.string.facebook_app_id)
        val clientToken = getString(R.string.facebook_client_token)
        if (appId == "YOUR_META_APP_ID" || clientToken == "YOUR_META_CLIENT_TOKEN") {
            status = "أضف META_APP_ID وMETA_CLIENT_TOKEN إلى GitHub Secrets أولاً."
            return
        }
        LoginManager.getInstance().setLoginBehavior(LoginBehavior.NATIVE_WITH_FALLBACK)
        LoginManager.getInstance().logInWithReadPermissions(this, listOf("public_profile", "email"))
    }

    private fun loadProfile(token: AccessToken) {
        GraphRequest.newMeRequest(token) { obj, response ->
            if (response?.error != null || obj == null) {
                status = "تعذر تحميل الملف الشخصي: ${response?.error?.errorMessage ?: "لا توجد بيانات"}"
                return@newMeRequest
            }
            displayName = obj.optString("name")
            email = obj.optString("email")
            userId = obj.optString("id")
            picture = obj.optJSONObject("picture")?.optJSONObject("data")?.optString("url").orEmpty()
            status = "متصل باسم ${displayName}. البيانات تعتمد على صلاحيات Meta."
        }.apply {
            parameters = Bundle().apply { putString("fields", "id,name,email,picture.type(large)") }
            executeAsync()
        }
    }

    private fun requestSection(title: String) {
        val section = when (title) {
            "المنشورات" -> MetaGraphData.Section.POSTS
            "الصور" -> MetaGraphData.Section.PHOTOS
            "الفيديوهات" -> MetaGraphData.Section.VIDEOS
            else -> MetaGraphData.Section.FRIENDS
        }
        val token = AccessToken.getCurrentAccessToken()
        if (token == null) { status = "سجّل الدخول أولاً."; return }
        activeSection = section
        sectionRecords = emptyList()
        nextCursor = null
        if (!token.permissions.contains(section.permission)) {
            pendingSection = section
            status = "نطلب إذن ${section.permission} من Meta. قد يتطلب موافقة ومراجعة التطبيق."
            LoginManager.getInstance().logInWithReadPermissions(this, listOf(section.permission))
            return
        }
        loadSection(section)
    }

    private fun loadSection(section: MetaGraphData.Section, after: String? = null) {
        val token = AccessToken.getCurrentAccessToken()
        if (token == null) { status = "انتهت جلسة Facebook؛ سجّل الدخول مجدداً."; return }
        status = "جارٍ تحميل ${section.title} من Meta Graph API..."
        MetaGraphData.load(token, section, after) { page ->
            runOnUiThread {
                if (page.error != null) {
                    status = "تعذر تحميل ${section.title}: ${page.error}"
                    nextCursor = null
                } else {
                    sectionRecords = if (after.isNullOrBlank()) page.items else sectionRecords + page.items
                    nextCursor = page.nextCursor
                    val total = page.total?.let { " من أصل $it" }.orEmpty()
                    status = "وصلت ${sectionRecords.size}$total من ${section.title} من Meta."
                }
            }
        }
    }

    private fun requestPosts() {
        val token = AccessToken.getCurrentAccessToken()
        if (token == null) { status = "سجّل الدخول أولاً."; return }
        if (!token.permissions.contains("user_posts")) {
            LoginManager.getInstance().logInWithReadPermissions(this, listOf("public_profile", "user_posts"))
            status = "قد تتطلب user_posts موافقة Meta ومراجعة التطبيق. أعد المحاولة بعد منح الصلاحية."
            return
        }
        val request = GraphRequest.newGraphPathRequest(token, "me/posts", GraphRequest.Callback { response ->
            val error = response?.error
            if (error != null) {
                status = "تعذر تحميل المنشورات: ${error.errorMessage}"
            } else {
                val data = response?.jsonObject?.optJSONArray("data")
                val result = mutableListOf<SocialPost>()
                if (data != null) for (i in 0 until data.length()) {
                    val item = data.optJSONObject(i) ?: continue
                    result += SocialPost(item.optString("id"), item.optString("message").ifBlank { "منشور بدون نص" }, item.optString("permalink_url"), item.optString("full_picture"))
                }
                posts = result
                status = "تم استلام ${result.size} منشوراً من Graph API."
            }
        })
        request.parameters = Bundle().apply {
            putString("fields", "id,message,created_time,permalink_url,full_picture")
            putString("limit", "25")
        }
        request.executeAsync()
    }

    private fun open(url: String) { runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) } }
    private fun share(text: String) {
        val intent = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, text) }
        startActivity(Intent.createChooser(intent, "مشاركة عبر"))
    }

    @Deprecated("Facebook SDK callback")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        callbackManager.onActivityResult(requestCode, resultCode, data)
    }
}

private data class SocialPost(val id: String, val text: String, val url: String, val image: String)

@Composable
private fun SocialCanvasScreen(
    signedIn: Boolean, name: String, email: String, id: String, picture: String, status: String,
    posts: List<SocialPost>, sectionRecords: List<JSONObject>, activeSection: MetaGraphData.Section,
    hasMore: Boolean, onLoadSection: (String) -> Unit, onLoadMore: () -> Unit,
    onLogin: () -> Unit, onLogout: () -> Unit, onLoadPosts: () -> Unit, onRegister: () -> Unit,
    onOpen: () -> Unit, onMessenger: () -> Unit,
    notifications: List<CapturedNotification>, notificationAccess: Boolean,
    onNotificationSettings: () -> Unit, onShare: (String) -> Unit
) {
    var tab by remember { mutableStateOf("الرئيسية") }
    var draft by remember { mutableStateOf("") }
    val context = LocalContext.current
    Scaffold(
        containerColor = Canvas,
        topBar = {
            Column(Modifier.background(Color.White)) {
                Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("SocialCanvas", color = Accent, fontSize = 23.sp, fontWeight = FontWeight.ExtraBold)
                        Text("مساحتك الاجتماعية", color = Muted, fontSize = 11.sp)
                    }
                    IconButton(onClick = onOpen) { Icon(Icons.Default.OpenInNew, "Facebook") }
                }
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.Start) {
                    listOf("الرئيسية", "المنشورات", "الصور", "الفيديوهات", "الأصدقاء", "الإشعارات", "الملف الشخصي", "الرسائل", "الإعدادات").forEach {
                        Text(it, Modifier.clickable { tab = it }.padding(10.dp), color = if (tab == it) Accent else Muted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    ) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = Color(0xFF202746))) {
                    Column(Modifier.fillMaxWidth().padding(17.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        Text("حساب Facebook الشخصي", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Text(status, color = Color(0xFFDDE1FA), fontSize = 12.sp)
                        if (signedIn) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (picture.isNotBlank()) AsyncImage(picture, "الصورة الشخصية", Modifier.size(48.dp).background(Color.White, CircleShape))
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text(name.ifBlank { "تم تسجيل الدخول" }, color = Color.White, fontWeight = FontWeight.Bold)
                                    if (email.isNotBlank()) Text(email, color = Color(0xFFDDE1FA), fontSize = 11.sp)
                                }
                            }
                            Text("معرّف الحساب: $id", color = Color(0xFFDDE1FA), fontSize = 10.sp)
                            OutlinedButton(onClick = onLogout, modifier = Modifier.fillMaxWidth()) { Text("تسجيل الخروج") }
                        } else {
                            Button(onClick = onLogin, modifier = Modifier.fillMaxWidth()) { Text("تسجيل الدخول عبر Facebook") }
                            TextButton(onClick = onRegister) { Text("إنشاء حساب جديد من Facebook الرسمي") }
                        }
                    }
                }
            }
            when (tab) {
                "المنشورات", "الصور", "الفيديوهات", "الأصدقاء" -> {
                    item {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(tab, Modifier.weight(1f), color = Ink, fontWeight = FontWeight.Bold)
                            TextButton(onClick = { onLoadSection(tab) }, enabled = signedIn) { Text("تحميل من Meta") }
                        }
                        Text(
                            when (tab) {
                                "الأصدقاء" -> "تنبيه: Meta لا تعيد كل الأصدقاء؛ يظهر فقط ما تسمح به صلاحية user_friends."
                                "الصور" -> "صور الحساب التي تسمح Meta بإرجاعها بعد منح user_photos."
                                "الفيديوهات" -> "فيديوهات الحساب التي تسمح Meta بإرجاعها بعد منح user_videos."
                                else -> "منشورات الحساب التي تسمح Meta بإرجاعها بعد منح user_posts."
                            },
                            color = Muted, fontSize = 11.sp
                        )
                    }
                    if (sectionRecords.isEmpty()) item {
                        InfoCard("لا توجد بيانات محمّلة", "اضغط «تحميل من Meta». إذا لم تمنح Meta الصلاحية أو رفضت التطبيق فسيظهر سبب الخطأ، ولن تُعرض بيانات تجريبية.")
                    }
                    items(sectionRecords, key = { it.optString("id") + "_" + it.hashCode() }) { record ->
                        val title = record.optString("name").ifBlank {
                            record.optString("message").ifBlank { record.optString("title").ifBlank { "عنصر من حسابك" } }
                        }
                        val details = buildString {
                            listOf("created_time", "description", "permalink_url", "link").forEach { key ->
                                val value = record.optString(key)
                                if (value.isNotBlank() && value != "null") append("$key: $value\\n")
                            }
                            val idValue = record.optString("id")
                            if (idValue.isNotBlank()) append("ID: $idValue")
                        }
                        Card(colors = CardDefaults.cardColors(containerColor = Color.White)) {
                            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                val photoUrl = record.optString("picture").takeIf { it.isNotBlank() && it != "null" }
                                    ?: record.optJSONArray("images")?.optJSONObject(0)?.optString("source")?.takeIf { it.isNotBlank() && it != "null" }
                                if (photoUrl != null) AsyncImage(photoUrl, "وسائط من Facebook", Modifier.fillMaxWidth().heightIn(max = 260.dp))
                                Text(title, color = Ink, fontWeight = FontWeight.SemiBold)
                                Text(details.ifBlank { "استجابة حقيقية من Graph API." }, color = Muted, fontSize = 11.sp)
                            }
                        }
                    }
                    if (hasMore) item {
                        OutlinedButton(onClick = onLoadMore, modifier = Modifier.fillMaxWidth()) { Text("تحميل المزيد") }
                    }
                }
                "الرئيسية" -> {
                    item {
                        Card(colors = CardDefaults.cardColors(containerColor = Color.White)) {
                            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("مشاركة نص", fontWeight = FontWeight.Bold)
                                OutlinedTextField(draft, { draft = it }, modifier = Modifier.fillMaxWidth(), placeholder = { Text("بم تفكر؟") }, minLines = 2)
                                Button(onClick = { if (draft.isNotBlank()) onShare(draft) }, enabled = draft.isNotBlank(), modifier = Modifier.fillMaxWidth()) { Text("مشاركة عبر Android") }
                                Text("المشاركة تفتح نافذة النظام؛ لا يتم النشر الصامت على ملفك الشخصي.", color = Muted, fontSize = 11.sp)
                            }
                        }
                    }
                    item {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("منشورات حسابك", Modifier.weight(1f), color = Ink, fontWeight = FontWeight.Bold)
                            TextButton(onClick = onLoadPosts, enabled = signedIn) { Text("تحميل المنشورات") }
                        }
                    }
                    if (posts.isEmpty()) item { InfoCard("لا توجد منشورات محمّلة", "يتطلب جلب المنشورات صلاحية user_posts وقد تتطلب مراجعة Meta.") }
                    items(posts, key = { it.id }) { post ->
                        Card(colors = CardDefaults.cardColors(containerColor = Color.White)) {
                            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(post.text, color = Ink)
                                if (post.image.isNotBlank()) AsyncImage(post.image, "صورة المنشور", Modifier.fillMaxWidth().heightIn(max = 260.dp))
                                if (post.url.isNotBlank()) TextButton(onClick = { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(post.url))) } }) { Text("فتح المنشور في Facebook") }
                            }
                        }
                    }
                }
                "الإشعارات" -> {
                    item {
                        InfoCard(
                            "إشعارات Facebook على الهاتف",
                            if (notificationAccess) "تم منح SocialCanvas إذن قراءة الإشعارات التي يعرضها Android من تطبيقي Facebook وMessenger. تُحفظ العناوين والنصوص محلياً على الجهاز." else "لإظهار إشعارات Facebook وMessenger هنا، فعّل إذن الوصول إلى الإشعارات من إعدادات Android. هذا الإذن اختياري ويمكن إلغاؤه في أي وقت.",
                            if (notificationAccess) "تحديث الإشعارات" else "فتح إعدادات إذن الإشعارات",
                            onNotificationSettings
                        )
                    }
                    if (notifications.isEmpty()) item { InfoCard("لا توجد إشعارات محفوظة", "ستظهر هنا الإشعارات التي يسمح Android للتطبيق بقراءتها بعد تفعيل الإذن.") }
                    items(notifications, key = { it.key }) { notice ->
                        Card(colors = CardDefaults.cardColors(containerColor = Color.White)) {
                            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Text(notice.source, color = Accent, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                Text(notice.title, color = Ink, fontWeight = FontWeight.SemiBold)
                                if (notice.text.isNotBlank()) Text(notice.text, color = Muted, fontSize = 12.sp)
                                Text(java.text.DateFormat.getDateTimeInstance().format(java.util.Date(notice.whenMillis)), color = Muted, fontSize = 10.sp)
                            }
                        }
                    }
                }
                "الملف الشخصي" -> item { InfoCard("الملف الشخصي", "الاسم: $name\nالبريد: $email\nالمعرّف: $id") }
                "الرسائل" -> item { InfoCard("Messenger", "لا تتيح Meta وصولاً عاماً إلى صندوق رسائل الحساب الشخصي عبر Graph API. افتح Messenger الرسمي.", "فتح Messenger", onMessenger) }
                else -> {
                    item { InfoCard("الإعدادات والخصوصية", "لا يخزن التطبيق كلمة مرور Facebook. يمكنك تسجيل الخروج وإلغاء الصلاحيات من إعدادات حسابك.") }
                    item { InfoCard("حدود Meta", "لا تتاح للتطبيقات الخارجية كل الرسائل أو القصص أو الإشعارات أو قائمة الأصدقاء الكاملة أو النشر المباشر على الملف الشخصي.") }
                }
            }
        }
    }
}

@Composable
private fun InfoCard(title: String, body: String, action: String? = null, onAction: (() -> Unit)? = null) {
    Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(18.dp)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, color = Ink, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Text(body, color = Muted, fontSize = 12.sp, lineHeight = 19.sp)
            if (action != null && onAction != null) TextButton(onClick = onAction) { Text(action) }
        }
    }
}
