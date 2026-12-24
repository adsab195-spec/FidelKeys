package app.fidelkeys.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

@Composable
internal fun EmojiCategoryIcon(index: Int, color: Color) {
    Canvas(Modifier.size(20.dp)) {
        val u = size.minDimension / 24f
        val stroke = Stroke(1.7f*u, cap = StrokeCap.Round)
        fun p(x: Int,y: Int) = Offset(x*u,y*u)
        fun l(x:Int,y:Int,a:Int,b:Int) = drawLine(color,p(x,y),p(a,b),1.7f*u,StrokeCap.Round)
        fun c(x:Int,y:Int,r:Int) = drawCircle(color,r*u,p(x,y),style=stroke)
        fun path(vararg xy:Int) { drawPath(Path().apply { moveTo(xy[0]*u,xy[1]*u); for(i in 2 until xy.size step 2) lineTo(xy[i]*u,xy[i+1]*u) },color,style=stroke) }
        when(index) {
            0 -> { c(12,12,9); l(12,6,12,12); l(12,12,16,14) }
            1 -> { c(12,12,9); c(9,9,1); c(15,9,1); drawArc(color,20f,140f,false,p(7,9),Size(10*u,8*u),style=stroke) }
            2 -> { c(12,7,4); path(4,21,4,18,8,14,16,14,20,18,20,21) }
            3 -> { drawPath(Path().apply { moveTo(12*u,20*u); cubicTo(0f,12*u,1*u,3*u,7*u,4*u); quadraticBezierTo(10*u,4*u,12*u,7*u); quadraticBezierTo(18*u,0f,21*u,7*u); quadraticBezierTo(24*u,12*u,12*u,20*u) },color,style=stroke) }
            4 -> { path(12,21,12,11,4,4,4,11,12,16,20,9,20,3,12,11); }
            5 -> { l(6,3,6,21); path(3,3,3,9,6,12,9,9,9,3); path(18,3,15,7,15,12,18,12,18,21,18,3) }
            6 -> { c(12,12,9); path(8,10,12,7,16,10,15,15,9,15,8,10); l(12,7,12,3); l(9,15,6,19); l(15,15,18,19) }
            7 -> { path(3,16,3,11,6,6,18,6,21,11,21,16,3,16); l(3,11,21,11); c(6,18,2); c(18,18,2) }
            8 -> { c(12,9,6); path(8,14,9,18,15,18,16,14); l(10,21,14,21) }
            9 -> { l(5,3,5,21); path(5,4,19,4,16,9,19,14,5,14) }
            10 -> { path(12,2,15,9,22,12,15,15,12,22,9,15,2,12,9,9,12,2) }
            11 -> { c(10,10,6); l(15,15,21,21) }
            else -> { l(6,6,18,18); l(18,6,6,18) }
        }
    }
}
