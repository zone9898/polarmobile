package com.polardistributers.polarmobile

import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { PolarScreen() }
    }
}

@Composable
fun PolarScreen() {
    val navy = Color(0xFF081C31)
    val ice = Color(0xFF7EC8F2)
    var taps by remember { mutableIntStateOf(0) }

    Surface(modifier = Modifier.fillMaxSize(), color = navy) {
        Column(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text("PolarMobile", color = ice, fontSize = 32.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            Text("The build pipeline works.", color = Color.White, fontSize = 18.sp)
            Spacer(Modifier.height(6.dp))
            Text(
                "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}) on ${Build.MANUFACTURER} ${Build.MODEL}",
                color = Color(0xFF9DB8CF),
                fontSize = 13.sp
            )
            Spacer(Modifier.height(28.dp))
            Button(
                onClick = { taps++ },
                colors = ButtonDefaults.buttonColors(containerColor = ice, contentColor = Color(0xFF06223D))
            ) {
                Text("Tap me: $taps")
            }
        }
    }
}
