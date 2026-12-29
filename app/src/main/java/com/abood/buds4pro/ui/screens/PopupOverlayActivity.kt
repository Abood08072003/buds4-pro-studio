package com.abood.buds4pro.ui.screens

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.abood.buds4pro.BudsApplication
import com.abood.buds4pro.protocol.BudsProtocolEncoder
import com.abood.buds4pro.ui.MainActivity
import com.abood.buds4pro.ui.components.Buds4ProHeroArtwork
import com.abood.buds4pro.ui.components.OneUiNoiseControlBar
import com.abood.buds4pro.ui.theme.LocalOneUiColors
import com.abood.buds4pro.ui.theme.OneUiTheme

/**
 * Official Samsung-style bottom sheet pop-up shown on Case-Open (BLE 0x0075) or Bluetooth connect.
 */
class PopupOverlayActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            OneUiTheme {
                val c = LocalOneUiColors.current
                val state by BudsApplication.instance.rfcomm.state.collectAsState()

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { finish() }
                        ),
                    contentAlignment = Alignment.BottomCenter
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp)
                            .clip(RoundedCornerShape(30.dp))
                            .background(c.cardSurface)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = {}
                            )
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = state.deviceName,
                            color = c.textPrimary,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(4.dp))
                        val batLine = if (state.batteryLeft >= 0) {
                            "L ${state.batteryLeft}%  •  R ${state.batteryRight}%  |  Case ${if (state.batteryCase >= 0) "${state.batteryCase}%" else "—"}"
                        } else {
                            "Galaxy Buds4 Pro Ready"
                        }
                        Text(text = batLine, color = c.textSecondary, fontSize = 13.5.sp)

                        Buds4ProHeroArtwork(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(130.dp)
                        )

                        OneUiNoiseControlBar(
                            selectedMode = state.noiseControlMode,
                            onSelectMode = { mode ->
                                BudsApplication.instance.rfcomm.sendAsync(
                                    BudsProtocolEncoder.setNoiseControl(mode)
                                ) { it.copy(noiseControlMode = mode) }
                            }
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            TextButton(onClick = { finish() }) {
                                Text("Close", color = c.textSecondary)
                            }
                            Button(
                                onClick = {
                                    startActivity(Intent(this@PopupOverlayActivity, MainActivity::class.java))
                                    finish()
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = c.accentBlue),
                                shape = RoundedCornerShape(20.dp)
                            ) {
                                Text("Open Buds4 Pro", color = Color.White)
                            }
                        }
                    }
                }
            }
        }
    }
}
