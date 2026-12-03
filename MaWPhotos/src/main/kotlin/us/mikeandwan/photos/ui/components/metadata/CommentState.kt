package us.mikeandwan.photos.ui.components.metadata

import us.mikeandwan.photos.domain.models.Comment

class CommentState(
    val comments: List<Comment> = emptyList(),
    val fetchComments: () -> Unit = {},
    val addComment: (String) -> Unit = {},
)
