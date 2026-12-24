package com.socialcanvas.app

import android.os.Bundle
import com.facebook.AccessToken
import com.facebook.GraphRequest
import com.facebook.GraphResponse
import org.json.JSONObject

/**
 * Small Graph API client. It only requests fields for the selected edge and
 * returns server data verbatim; it never manufactures fallback records.
 */
internal object MetaGraphData {
    enum class Section(val title: String, val edge: String, val permission: String, val fields: String) {
        POSTS("المنشورات", "me/posts", "user_posts",
            "id,message,created_time,permalink_url,full_picture,attachments,reactions.summary(true),comments.summary(true)"),
        PHOTOS("الصور", "me/photos", "user_photos",
            "id,name,created_time,link,images,picture,album"),
        VIDEOS("الفيديوهات", "me/videos", "user_videos",
            "id,title,description,created_time,permalink_url,picture"),
        FRIENDS("الأصدقاء المتاحون", "me/friends", "user_friends",
            "id,name,picture")
    }

    data class Page(
        val items: List<JSONObject>,
        val nextCursor: String?,
        val total: Int?,
        val error: String?
    )

    fun load(
        token: AccessToken,
        section: Section,
        after: String? = null,
        callback: (Page) -> Unit
    ) {
        val params = Bundle().apply {
            putString("fields", section.fields)
            putString("limit", "25")
            if (!after.isNullOrBlank()) putString("after", after)
        }
        val request = GraphRequest.newGraphPathRequest(token, section.edge, GraphRequest.Callback { response ->
            callback(parse(response))
        })
        request.parameters = params
        request.executeAsync()
    }

    private fun parse(response: GraphResponse?): Page {
        val error = response?.error
        if (error != null) return Page(emptyList(), null, null, error.errorMessage ?: "Graph API error")
        val root = response?.jsonObject
            ?: return Page(emptyList(), null, null, "لم تُرجع Meta استجابة قابلة للقراءة.")
        val data = root.optJSONArray("data")
        val items = buildList {
            if (data != null) for (index in 0 until data.length()) {
                data.optJSONObject(index)?.let(::add)
            }
        }
        val paging = root.optJSONObject("paging")
        val cursors = paging?.optJSONObject("cursors")
        val next = cursors?.optString("after")?.takeIf { it.isNotBlank() && it != "null" }
        val summary = root.optJSONObject("summary")
        val total = if (summary?.has("total_count") == true) summary.optInt("total_count") else null
        return Page(items, next, total, null)
    }
}
