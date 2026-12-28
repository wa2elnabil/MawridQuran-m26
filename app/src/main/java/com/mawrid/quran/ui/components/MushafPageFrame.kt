package com.mawrid.quran.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import com.mawrid.quran.ui.theme.MushafOrnamentPalette

/** Ornate manuscript border, drawn behind content without changing its measurement. */
@Composable
fun MushafPageFrame(palette: MushafOrnamentPalette, modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit) {
    Box(modifier = modifier.fillMaxSize()) {
        Canvas(Modifier.matchParentSize()) {
            val w=size.width; val h=size.height; val e=2.5.dp.toPx(); val i=6.dp.toPx()
            val g=palette.gold; val a=palette.accent
            drawRect(palette.frame.copy(alpha=.82f),Offset(e,e),Size(w-2*e,h-2*e),style=Stroke(.9.dp.toPx()))
            drawRect(g.copy(alpha=.78f),Offset(e+2.dp.toPx(),e+2.dp.toPx()),
                Size(w-2*(e+2.dp.toPx()),h-2*(e+2.dp.toPx())),style=Stroke(.55.dp.toPx()))
            drawRect(palette.frameInner.copy(alpha=.58f),Offset(i,i),Size(w-2*i,h-2*i),style=Stroke(.7.dp.toPx()))
            val n=13.dp.toPx()
            listOf(Triple(Offset(n,n),1f,1f),Triple(Offset(w-n,n),-1f,1f),
                Triple(Offset(n,h-n),1f,-1f),Triple(Offset(w-n,h-n),-1f,-1f))
                .forEach { (p,x,y) -> corner(p,x,y,g,a) }
            medallion(Offset(w/2,e+1.dp.toPx()),g,a)
            medallion(Offset(w/2,h-e-1.dp.toPx()),g,a)
            drawCircle(g.copy(alpha=.75f),3.dp.toPx(),Offset(e+1.dp.toPx(),h/2),style=Stroke(.6.dp.toPx()))
            drawCircle(g.copy(alpha=.75f),3.dp.toPx(),Offset(w-e-1.dp.toPx(),h/2),style=Stroke(.6.dp.toPx()))
        }
        content()
    }
}

private fun DrawScope.corner(o:Offset,sx:Float,sy:Float,g:androidx.compose.ui.graphics.Color,a:androidx.compose.ui.graphics.Color) {
    val u=1.dp.toPx()
    val p=Path().apply {
        moveTo(o.x+sx*u,o.y+sy*27*u)
        cubicTo(o.x+sx*u,o.y+sy*12*u,o.x+sx*9*u,o.y+sy*4*u,o.x+sx*27*u,o.y+sy*u)
        cubicTo(o.x+sx*17*u,o.y+sy*10*u,o.x+sx*10*u,o.y+sy*17*u,o.x+sx*u,o.y+sy*27*u)
    }
    drawPath(p,g.copy(alpha=.9f),style=Stroke(.9.dp.toPx()))
    val c=o+Offset(sx*8.5f*u,sy*8.5f*u)
    drawCircle(g,6*u,c,style=Stroke(.65.dp.toPx()))
    drawCircle(a,4.5f*u,c,style=Stroke(.55.dp.toPx()))
    for(k in 0 until 8) rotate(k*45f,pivot=c) {
        drawOval(g,Offset(c.x-1.1f*u,c.y-4*u),Size(2.2f*u,4*u),style=Stroke(.6.dp.toPx()))
    }
    drawCircle(a,1.1f*u,c)
    leaf(o+Offset(sx*8*u,sy*17*u),sx,sy,4.5f*u,a)
    leaf(o+Offset(sx*17*u,sy*8*u),-sx,-sy,4f*u,a)
    leaf(o+Offset(sx*22*u,sy*3*u),sx,sy,3f*u,g)
    val q=Path().apply {
        moveTo(o.x+sx*2*u,o.y+sy*22*u)
        cubicTo(o.x+sx*9*u,o.y+sy*18*u,o.x+sx*7*u,o.y+sy*12*u,o.x+sx*18*u,o.y+sy*8*u)
        cubicTo(o.x+sx*12*u,o.y+sy*17*u,o.x+sx*19*u,o.y+sy*19*u,o.x+sx*22*u,o.y+sy*2*u)
    }
    drawPath(q,a.copy(alpha=.85f),style=Stroke(.7.dp.toPx()))
}

private fun DrawScope.leaf(c:Offset,sx:Float,sy:Float,l:Float,color:androidx.compose.ui.graphics.Color) {
    val p=Path().apply {
        moveTo(c.x,c.y)
        quadraticTo(c.x+sx*l*.8f,c.y-sy*l*.1f,c.x+sx*l,c.y-sy*l)
        quadraticTo(c.x+sx*l*.1f,c.y-sy*l*.8f,c.x,c.y)
    }
    drawPath(p,color,style=Stroke(.65.dp.toPx()))
    drawLine(color.copy(alpha=.7f),c,Offset(c.x+sx*l*.8f,c.y-sy*l*.8f),.45.dp.toPx())
}

private fun DrawScope.medallion(c:Offset,g:androidx.compose.ui.graphics.Color,a:androidx.compose.ui.graphics.Color) {
    val r=4.dp.toPx()
    val p=Path().apply {
        moveTo(c.x,c.y-r)
        cubicTo(c.x+r*.65f,c.y-r*.35f,c.x+r*.65f,c.y+r*.35f,c.x,c.y+r)
        cubicTo(c.x-r*.65f,c.y+r*.35f,c.x-r*.65f,c.y-r*.35f,c.x,c.y-r)
        close()
    }
    drawPath(p,g,style=Stroke(.7.dp.toPx()))
    drawCircle(a,1.dp.toPx(),c)
}