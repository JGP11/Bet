package com.bet.presentation

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

private fun icono(trazo: String) = ImageVector.Builder(
    defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f,
).addPath(addPathNodes(trazo), fill = SolidColor(Color.Black)).build()

val IconoCopiar = icono("M16,1H4C2.9,1 2,1.9 2,3v14h2V3h12V1zM19,5H8C6.9,5 6,5.9 6,7v14c0,1.1 0.9,2 2,2h11c1.1,0 2,-0.9 2,-2V7C21,5.9 20.1,5 19,5zM19,21H8V7h11v14z")
// Recortado al boleto, sin márgenes en blanco.
val LogoBet = ImageVector.Builder(defaultWidth = 56.dp, defaultHeight = 36.dp, viewportWidth = 56f, viewportHeight = 36f)
    .addGroup(translationX = -20f, translationY = -30f)
    .addPath(addPathNodes("M20,30H76V41A7,7 0,0 0,76 55V66H20V55A7,7 0,0 0,20 41Z"), fill = SolidColor(Color(0xFF3A3D42)))
    .addPath(addPathNodes("M32,57L43,47L51,52L64,39"), stroke = SolidColor(Color.White), strokeLineWidth = 5f)
    .clearGroup()
    .build()
val IconoInicio = icono("M10,20v-6h4v6h5v-8h3L12,3 2,12h3v8z")
val IconoAjustes = icono("M3,17v2h6v-2H3zM3,5v2h10V5H3zM13,21v-2h8v-2h-8v-2h-2v6h2zM7,9v2H3v2h4v2h2V9H7zM21,13v-2H11v2h10zM15,9h2V7h4V5h-4V3h-2v6z")
val IconoCuentas = icono("M3,5h16v2H5v2h16v11H3zM16,13v3h3v-3z")
val IconoRespaldo = icono("M5,20h14v-2H5v2zM19,9h-4V3H9v6H5l7,7 7,-7z")
val IconoVolver = icono("M20,11H7.8l5.6,-5.6L12,4l-8,8 8,8 1.4,-1.4L7.8,13H20z")
val IconoAbrir = icono("M10,6L8.6,7.4 13.2,12 8.6,16.6 10,18l6,-6z")
val IconoMas = icono("M12,8a2,2 0,1 0,0 -4,2 2,0 0,0 0,4zM12,10a2,2 0,1 0,0 4,2 2,0 0,0 0,-4zM12,16a2,2 0,1 0,0 4,2 2,0 0,0 0,-4z")
val IconoCatalogo = icono("M4,6h2v2H4zM8,6h12v2H8zM4,11h2v2H4zM8,11h12v2H8zM4,16h2v2H4zM8,16h12v2H8z")
val IconoCalendario = icono("M19,4h-1V2h-2v2H8V2H6v2H5C3.9,4 3,4.9 3,6v14c0,1.1 0.9,2 2,2h14c1.1,0 2,-0.9 2,-2V6C21,4.9 20.1,4 19,4zM19,20H5V10h14v10z")
