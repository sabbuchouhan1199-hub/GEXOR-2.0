package com.gexor.runtime.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import com.gexor.runtime.R

@Composable
fun Brand(compact: Boolean = false) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(painterResource(R.drawable.brand_mark), null,
            Modifier.size(if (compact) 56.dp else 88.dp))
        Text("GEXOR", fontWeight = FontWeight.SemiBold, letterSpacing = 3.sp,
            style = MaterialTheme.typography.labelLarge)
    }
}
