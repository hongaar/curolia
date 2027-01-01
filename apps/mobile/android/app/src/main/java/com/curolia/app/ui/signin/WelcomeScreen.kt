package com.curolia.app.ui.signin

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.curolia.app.R
import com.curolia.app.ui.form.FormButton
import com.curolia.app.ui.form.FormOutlinedButton

/**
 * The first screen for someone who is not signed in: the sign in screens' map and logo, the
 * app's name and line, and the way to sign up or log in. It follows the web's
 * `NativeAppLandingPage`, without its photo.
 */
@Composable
fun WelcomeScreen(onSignUp: () -> Unit, onLogIn: () -> Unit) {
    // Behind the welcome lie the pages of whoever signed out, or nothing: back leaves the app.
    val activity = LocalContext.current as? Activity
    BackHandler { activity?.finish() }
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Image(
            painterResource(if (dark) R.drawable.contour_map_dark else R.drawable.contour_map),
            contentDescription = null,
            modifier = Modifier.matchParentSize(),
            alignment = Alignment.TopCenter,
            contentScale = ContentScale.Crop,
        )
        // The map's lines fade out behind the logo, the words and the buttons.
        val paper = MaterialTheme.colorScheme.background
        Box(
            Modifier.matchParentSize().background(
                Brush.verticalGradient(
                    0f to paper.copy(alpha = 0f),
                    0.3f to paper.copy(alpha = 0.8f),
                    1f to paper.copy(alpha = 0.92f),
                ),
            ),
        )
        Column(
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 24.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.weight(1f))
            Image(
                painterResource(if (dark) R.drawable.logo_dark else R.drawable.logo),
                contentDescription = null,
                modifier = Modifier.size(96.dp),
            )
            Spacer(Modifier.height(20.dp))
            Text("Curolia", style = MaterialTheme.typography.displaySmall, color = MaterialTheme.colorScheme.onBackground)
            Spacer(Modifier.height(8.dp))
            Text(
                "Remember every place you go",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.weight(1f))
            Column(
                Modifier.fillMaxWidth().widthIn(max = 448.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                FormButton(onClick = onSignUp, modifier = Modifier.fillMaxWidth()) { Text("Sign up") }
                FormOutlinedButton(onClick = onLogIn, modifier = Modifier.fillMaxWidth()) { Text("Log in") }
            }
        }
    }
}
