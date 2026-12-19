package com.example.chatbot.userI
import com.example.chatbot.model.ChatMessage
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
@Composable
fun ChatBubble(message: ChatMessage) {

    val alignment =
        if (message.isUser)
            Alignment.End
        else
            Alignment.Start

    val bubbleColor =
        if (message.isUser)
            Color(0xFF007AFF)
        else
            Color(0xFFE9E9EB)

    val textColor =
        if (message.isUser)
            Color.White
        else
            Color.Black

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(8.dp),

        horizontalAlignment = alignment
    ) {

        Surface(
            color = bubbleColor,
            shape = RoundedCornerShape(12.dp)
        ) {

            Text(
                text = message.content,
                modifier = Modifier.padding(12.dp),
                color = textColor
            )
        }
    }
}
