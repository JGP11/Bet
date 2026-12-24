package com.bet.presentation

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

private fun icono(trazo: String) = ImageVector.Builder(
    defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f,
).addPath(addPathNodes(trazo), fill = SolidColor(Color.Black)).build()

val IconoInicio = icono("M10,20v-6h4v6h5v-8h3L12,3 2,12h3v8z")
val IconoAjustes = icono("M3,17v2h6v-2H3zM3,5v2h10V5H3zM13,21v-2h8v-2h-8v-2h-2v6h2zM7,9v2H3v2h4v2h2V9H7zM21,13v-2H11v2h10zM15,9h2V7h4V5h-4V3h-2v6z")
val IconoCuentas = icono("M3,5h16v2H5v2h16v11H3zM16,13v3h3v-3z")
val IconoRespaldo = icono("M5,20h14v-2H5v2zM19,9h-4V3H9v6H5l7,7 7,-7z")
val IconoVolver = icono("M20,11H7.8l5.6,-5.6L12,4l-8,8 8,8 1.4,-1.4L7.8,13H20z")
val IconoAbrir = icono("M10,6L8.6,7.4 13.2,12 8.6,16.6 10,18l6,-6z")
val IconoMas = icono("M12,8a2,2 0,1 0,0 -4,2 2,0 0,0 0,4zM12,10a2,2 0,1 0,0 4,2 2,0 0,0 0,-4zM12,16a2,2 0,1 0,0 4,2 2,0 0,0 0,-4z")
