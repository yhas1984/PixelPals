package com.pixelpals.qa.tarojardinero3

import android.content.res.AssetManager
import android.graphics.*
import com.pixelpals.app.core.care.scene.*
import com.pixelpals.app.core.domain.PetType.TARO
import com.pixelpals.app.feature.care.CarePropPainter
import kotlin.math.sin

/** Visual rehearsal with the standard tools, driven by contact points in the dressed cells. */
internal class CareReview(assets:AssetManager) {
    private val props=CarePropPainter()
    private val points=assets.open("anclajes.csv").bufferedReader().useLines { lines ->
        lines.drop(1).associate {
            val (age,clip,i,x,y)=it.split(',')
            Triple(age,clip,i.toInt()) to CarePoint(x.toFloat(),y.toFloat())
        }
    }

    fun draw(c:Canvas,paint:Paint,a:Atlas,id:String,p:Float):String {
        val action=CareSceneAction.valueOf(id.uppercase())
        val beat=CarePlayChoreography.sample(p,CarePlayVariation.DIRECT)
        val frames=a.care.getValue(id).frames
        val u=if(action==CareSceneAction.PLAY)beat.poseProgress else p
        val i=frames[(u*frames.size).toInt().coerceAtMost(frames.lastIndex)]
        val key="C$i"
        val x=500f
        val y=637f
        val side=365f*a.growth
        if(action==CareSceneAction.REST) props.draw(c,action,x,y,side*.88f,pet=TARO)
        a.draw(c,paint,key,x,y,side)
        if(action==CareSceneAction.REST)return key
        val anchor=points.getValue(Triple(a.age,id,i))
        val at=CarePoint(x+(anchor.x-128)*side/256,y+(anchor.y-238)*side/256)
        val size=side*when(action) {
            CareSceneAction.PLAY -> .28f
            CareSceneAction.FEED -> .22f
            CareSceneAction.MEDICINE -> .20f
            else -> .30f
        }
        val wave=sin(p*6f*Math.PI.toFloat())
        var amount=1f
        val tool=when(action) {
            CareSceneAction.FEED -> {
                val distance = (1f - p/.27f).coerceIn(0f,1f)
                amount = ((.32f-p)/.17f).coerceIn(0f,1f)
                CarePoint(at.x + side*.32f*distance,at.y + side*(.02f+.10f*distance))
            }
            CareSceneAction.PLAY -> {
                props.toyRotation = 720f*p
                CarePoint(at.x+side*(.125f+.023f*beat.travel),at.y+side*(.055f-.06f*beat.lift))
            }
            CareSceneAction.PET -> CarePoint(at.x+side*(.035f*wave-.065f),at.y-side*.05f)
            CareSceneAction.CLEAN -> CarePoint(at.x+side*(.043f*wave-.042f),at.y)
            CareSceneAction.MEDICINE -> {
                val distance = (1f - p/.25f).coerceIn(0f,1f) + ((p-.46f)/.22f).coerceIn(0f,1f)
                amount = ((.51f-p)/.16f).coerceIn(0f,1f)
                val target = CarePoint(at.x+side*.31f*distance,at.y+side*.08f*distance)
                CareSpoonGeometry.originAt(target,size)
            }
            CareSceneAction.REST -> error("Moss drawn behind Taro")
        }
        props.draw(c,action,tool.x,tool.y,size,amount,TARO)
        return key
    }
}
