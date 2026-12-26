package com.shafra.app.feature.auth

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shafra.app.R
import com.shafra.app.core.media.AvatarImageHelper
import com.shafra.app.core.theme.ShafraColors
import com.shafra.app.feature.dailyriddle.ui.components.CosmicBackground

@Composable
fun ProfileSetupScreen(
    suggestedName: String,
    isSaving: Boolean,
    onSaveProfile: (name: String, avatarBase64: String?) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var name by remember { mutableStateOf(suggestedName) }
    var avatarBase64 by remember { mutableStateOf<String?>(null) }
    var errorText by remember { mutableStateOf<String?>(null) }

    val avatarBitmap = remember(avatarBase64) {
        AvatarImageHelper.base64ToBitmap(avatarBase64)
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            avatarBase64 = AvatarImageHelper.uriToCompressedBase64(context, uri)
        }
    }

    val submitProfile = {
        val cleaned = name.trim()
        if (cleaned.length < 2) {
            errorText = "اكتب اسم لا يقل عن حرفين."
        } else if (!isSaving) {
            onSaveProfile(cleaned, avatarBase64)
        }
    }

    CosmicBackground(modifier = modifier) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 460.dp),
                shape = RoundedCornerShape(26.dp),
                color = ShafraColors.Surface,
                border = BorderStroke(1.2.dp, ShafraColors.VioletGlow.copy(alpha = 0.6f))
            ) {
                Column(
                    modifier = Modifier.padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = "جهّز حسابك في شفرة",
                        color = ShafraColors.IvoryText,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "اختر اسمك مرة واحدة بس — هيتثبت على إيميلك ومش هيتغير بعد كده",
                        color = ShafraColors.SecondaryText,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center,
                        lineHeight = 20.sp
                    )

                    Spacer(Modifier.height(18.dp))

                    Box(
                        modifier = Modifier
                            .size(92.dp)
                            .clickable {
                                photoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                        contentAlignment = Alignment.BottomEnd
                    ) {
                        if (avatarBitmap != null) {
                            Image(
                                bitmap = avatarBitmap.asImageBitmap(),
                                contentDescription = "صورتك",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(92.dp)
                                    .clip(CircleShape)
                                    .border(2.dp, ShafraColors.GoldLight, CircleShape)
                            )
                        } else {
                            Image(
                                painter = painterResource(id = R.drawable.shafra_logo),
                                contentDescription = "أيقونة شفرة",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(92.dp)
                                    .clip(CircleShape)
                                    .border(2.dp, ShafraColors.VioletGlow, CircleShape)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(ShafraColors.GoldLight),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AddAPhoto,
                                contentDescription = "اختيار صورة",
                                tint = ShafraColors.Background,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "اضغط على الصورة لتغييرها (اختياري)",
                        color = ShafraColors.VioletSoft,
                        fontSize = 12.sp
                    )

                    Spacer(Modifier.height(16.dp))

                    OutlinedTextField(
                        value = name,
                        onValueChange = {
                            name = it
                            errorText = null
                        },
                        placeholder = {
                            Text(text = "اكتب اسمك هنا...", color = ShafraColors.SecondaryText)
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { submitProfile() }),
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ShafraColors.VioletGlow,
                            unfocusedBorderColor = ShafraColors.BorderViolet,
                            focusedContainerColor = ShafraColors.SurfaceElevated,
                            unfocusedContainerColor = ShafraColors.SurfaceElevated,
                            focusedTextColor = ShafraColors.IvoryText,
                            unfocusedTextColor = ShafraColors.IvoryText,
                            cursorColor = ShafraColors.GoldLight
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (errorText != null) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = errorText.orEmpty(),
                            color = ShafraColors.Error,
                            fontSize = 13.sp
                        )
                    }

                    Spacer(Modifier.height(18.dp))

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color.Transparent,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(ShafraColors.GoldGradient)
                            .clickable(enabled = !isSaving) { submitProfile() }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = if (isSaving) "جاري الحفظ..." else "حفظ الاسم وبدء اللعب",
                                color = ShafraColors.Background,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 16.sp
                            )
                        }
                    }
                }
            }
        }
    }
}
