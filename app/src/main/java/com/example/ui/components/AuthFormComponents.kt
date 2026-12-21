package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.AutofillNode
import androidx.compose.ui.autofill.AutofillType
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalAutofill
import androidx.compose.ui.platform.LocalAutofillTree
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.DarkTealBorder
import com.example.ui.theme.GlassCardBorder
import com.example.ui.theme.RedDanger
import com.example.ui.theme.RoyalBlueAccent
import com.example.ui.theme.SeriesPurpleStart
import com.example.ui.theme.SlateTextPrimary
import com.example.ui.theme.SlateTextSecondary
import com.example.ui.theme.VibrantCyan

enum class AuthAutofillKind {
    EMAIL,
    PASSWORD
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun AuthPillTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    leadingIcon: ImageVector,
    isDark: Boolean,
    modifier: Modifier = Modifier,
    isPassword: Boolean = false,
    passwordVisible: Boolean = false,
    onTogglePasswordVisibility: (() -> Unit)? = null,
    trailingAction: (@Composable () -> Unit)? = null,
    isError: Boolean = false,
    keyboardType: KeyboardType = KeyboardType.Email,
    imeAction: ImeAction = ImeAction.Next,
    autofillKind: AuthAutofillKind? = null,
    onImeAction: () -> Unit = {}
) {
    val containerColor = if (isDark) Color(0x990F172A) else Color(0xCCF6F7FB)
    val borderColor = if (isDark) DarkTealBorder else GlassCardBorder
    val focusedBorder = if (isDark) CyanGlow else VibrantCyan
    val textColor = if (isDark) Color.White else SlateTextPrimary
    val hintColor = if (isDark) Color(0xFF94A3B8) else SlateTextSecondary

    val autofillTypes = remember(autofillKind) {
        when (autofillKind) {
            AuthAutofillKind.EMAIL -> listOf(AutofillType.EmailAddress)
            AuthAutofillKind.PASSWORD -> listOf(AutofillType.Password)
            null -> emptyList()
        }
    }

    val latestOnValueChange by rememberUpdatedState(onValueChange)
    val autofill = LocalAutofill.current
    val autofillTree = LocalAutofillTree.current
    val autofillNode = remember(autofillTypes) {
        if (autofillTypes.isNotEmpty()) {
            AutofillNode(
                autofillTypes = autofillTypes,
                onFill = { filled -> latestOnValueChange(filled) }
            )
        } else null
    }

    if (autofillNode != null) {
        DisposableEffect(autofillNode, autofillTree) {
            autofillTree += autofillNode
            onDispose {
                autofill?.cancelAutofillForNode(autofillNode)
            }
        }
    }

    val fieldModifier = if (autofillNode != null) {
        modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 54.dp)
            .onGloballyPositioned { coords ->
                autofillNode.boundingBox = coords.boundsInWindow()
            }
            .onFocusChanged { focusState ->
                if (focusState.isFocused) {
                    autofill?.requestAutofillForNode(autofillNode)
                } else {
                    autofill?.cancelAutofillForNode(autofillNode)
                }
            }
    } else {
        modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 54.dp)
    }

    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        placeholder = {
            Text(
                text = placeholder,
                color = hintColor,
                fontSize = 14.sp
            )
        },
        leadingIcon = {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = hintColor,
                modifier = Modifier.size(20.dp)
            )
        },
        trailingIcon = when {
            trailingAction != null -> trailingAction
            isPassword && onTogglePasswordVisibility != null -> {
                {
                    IconButton(
                        onClick = onTogglePasswordVisibility,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = if (passwordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                            contentDescription = null,
                            tint = hintColor,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
            else -> null
        },
        visualTransformation = if (isPassword && !passwordVisible) {
            PasswordVisualTransformation()
        } else {
            VisualTransformation.None
        },
        keyboardOptions = KeyboardOptions(
            keyboardType = keyboardType,
            imeAction = imeAction
        ),
        keyboardActions = KeyboardActions(
            onNext = { onImeAction() },
            onDone = { onImeAction() }
        ),
        isError = isError,
        shape = RoundedCornerShape(50),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = containerColor,
            unfocusedContainerColor = containerColor,
            errorContainerColor = containerColor,
            focusedBorderColor = focusedBorder,
            unfocusedBorderColor = borderColor,
            errorBorderColor = RedDanger,
            focusedTextColor = textColor,
            unfocusedTextColor = textColor,
            cursorColor = focusedBorder
        ),
        modifier = fieldModifier
    )
}

@Composable
fun AuthPrimaryGradientButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isLoading: Boolean = false,
    enabled: Boolean = true
) {
    val pillShape = RoundedCornerShape(50)
    val gradientBrush = Brush.horizontalGradient(
        colors = listOf(
            SeriesPurpleStart,
            RoyalBlueAccent
        )
    )

    Button(
        onClick = onClick,
        enabled = enabled && !isLoading,
        shape = pillShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = Color.Transparent,
            disabledContainerColor = Color.Transparent,
            contentColor = Color.White,
            disabledContentColor = Color.White.copy(alpha = 0.7f)
        ),
        contentPadding = PaddingValues(0.dp),
        modifier = modifier
            .defaultMinSize(minHeight = 52.dp)
            .shadow(
                elevation = 12.dp,
                shape = pillShape,
                ambientColor = VibrantCyan.copy(alpha = 0.45f),
                spotColor = RoyalBlueAccent.copy(alpha = 0.45f)
            )
            .clip(pillShape)
            .background(gradientBrush)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 13.dp),
            contentAlignment = Alignment.Center
        ) {
            if (isLoading) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = Color.White,
                        strokeWidth = 2.dp
                    )
                    Text(
                        text = text,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            } else {
                Text(
                    text = text,
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }
        }
    }
}

@Composable
fun AuthGoogleButton(
    text: String,
    isDark: Boolean,
    isLoading: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bgColor = if (isDark) Color(0xCC111D30) else Color(0xEBFFFFFF)
    val borderColor = if (isDark) DarkTealBorder else GlassCardBorder
    val labelColor = if (isDark) Color.White else SlateTextPrimary

    OutlinedButton(
        onClick = onClick,
        enabled = enabled && !isLoading,
        shape = RoundedCornerShape(50),
        border = BorderStroke(1.dp, borderColor),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = bgColor,
            contentColor = labelColor
        ),
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp)
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                color = labelColor,
                strokeWidth = 2.dp
            )
            Spacer(modifier = Modifier.width(10.dp))
        } else {
            GoogleColorLogoMark(modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.width(12.dp))
        }
        Text(
            text = text,
            color = labelColor,
            fontSize = 14.5.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
fun GoogleColorLogoMark(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val strokeWidth = size.minDimension * 0.22f
        val inset = strokeWidth / 2f
        val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
        val topLeft = Offset(inset, inset)

        // Blue right & bottom-right arc
        drawArc(
            color = Color(0xFF4285F4),
            startAngle = -10f,
            sweepAngle = 95f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
        )
        // Green bottom-left arc
        drawArc(
            color = Color(0xFF34A853),
            startAngle = 85f,
            sweepAngle = 95f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
        )
        // Yellow left arc
        drawArc(
            color = Color(0xFFFBBC05),
            startAngle = 180f,
            sweepAngle = 55f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
        )
        // Red top arc
        drawArc(
            color = Color(0xFFEA4335),
            startAngle = 235f,
            sweepAngle = 85f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
        )
        // Horizontal blue bar
        val midY = size.height / 2f
        drawLine(
            color = Color(0xFF4285F4),
            start = Offset(size.width * 0.52f, midY),
            end = Offset(size.width - inset * 0.35f, midY),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Butt
        )
    }
}

@Composable
fun AuthRememberLoginToggle(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    label: String,
    isDark: Boolean,
    enabled: Boolean = true,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val cyan = if (isDark) CyanGlow else VibrantCyan
    val labelColor = if (isDark) Color(0xFFCBD5E1) else SlateTextSecondary
    val uncheckedBorder = if (isDark) Color(0xFF64748B) else Color(0xFF94A3B8)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .padding(end = 6.dp)
            .testTag(testTag)
    ) {
        Checkbox(
            checked = checked,
            onCheckedChange = null,
            enabled = enabled,
            colors = CheckboxDefaults.colors(
                checkedColor = cyan,
                uncheckedColor = uncheckedBorder,
                checkmarkColor = Color.White
            )
        )
        Text(
            text = label,
            color = labelColor,
            fontSize = 12.sp,
            lineHeight = 15.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun GoogleAccountAvatar(
    photoUrl: String?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    shape: Shape = CircleShape,
    fallbackIcon: ImageVector = Icons.Default.Person,
    fallbackIconTint: Color = Color.White,
    fallbackIconSize: Dp = 24.dp,
    backgroundBrush: Brush? = null,
    backgroundColor: Color = Color(0xFF5B3DF5)
) {
    val cleanUrl = remember(photoUrl) { photoUrl?.trim()?.takeIf { it.isNotBlank() } }
    var hasLoadedImage by remember(cleanUrl) { mutableStateOf(false) }
    val bgModifier = if (backgroundBrush != null) {
        Modifier.background(backgroundBrush)
    } else {
        Modifier.background(backgroundColor)
    }

    Box(
        modifier = modifier
            .clip(shape)
            .then(bgModifier),
        contentAlignment = Alignment.Center
    ) {
        if (!hasLoadedImage) {
            Icon(
                imageVector = fallbackIcon,
                contentDescription = contentDescription,
                tint = fallbackIconTint,
                modifier = Modifier.size(fallbackIconSize)
            )
        }
        if (cleanUrl != null) {
            val context = LocalContext.current
            val imageRequest = remember(cleanUrl, context) {
                ImageRequest.Builder(context)
                    .data(cleanUrl)
                    .crossfade(true)
                    .build()
            }
            AsyncImage(
                model = imageRequest,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                onSuccess = { hasLoadedImage = true },
                onError = { hasLoadedImage = false },
                modifier = Modifier.matchParentSize()
            )
        }
    }
}
