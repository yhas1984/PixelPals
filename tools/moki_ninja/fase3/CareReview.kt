package com.pixelpals.qa.mokininja3

import android.content.res.AssetManager
import android.graphics.*
import com.pixelpals.app.core.care.scene.*
import com.pixelpals.app.core.domain.PetType.MOKI
import com.pixelpals.app.feature.care.CarePropPainter
import kotlin.math.sin

/** Visual rehearsal with the standard tools, driven by contact points in the dressed cells. */
internal class CareReview(assets:AssetManager) {
    private val props=CarePropPainter()
    private val thread=Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color=Color.rgb(238,144,164)
        strokeCap=Paint.Cap.ROUND
    }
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
        if(action==CareSceneAction.REST) props.draw(c,action,x,y,side*.88f,pet=MOKI)
        a.draw(c,paint,key,x,y,side)
        if(action==CareSceneAction.REST)return key
        val anchor=points.getValue(Triple(a.age,id,i))
        val at=CarePoint(x+(anchor.x-128)*side/256,y+(anchor.y-238)*side/256)
        val size=side*when(action) {
            CareSceneAction.PLAY -> .32f
            CareSceneAction.FEED -> .22f
            CareSceneAction.MEDICINE -> .23f
            else -> .30f
        }
        val wave=sin(p*6f*Math.PI.toFloat())
        var amount=1f
        val tool=when(action) {
            CareSceneAction.FEED -> {
                // Let the fly descend below the pupil before drawing it towards the cheek.
                val reach=1f-((p-.25f)/.37f).coerceIn(0f,1f)
                amount=reach
                val target=CarePoint(at.x-side*.36f*reach,at.y+side*.032f*reach)
                if(p in .2f.. .62f && reach>0f) {
                    thread.strokeWidth=side*.018f
                    c.drawLine(at.x,at.y,target.x,target.y,thread)
                }
                target
            }
            CareSceneAction.PLAY -> CarePoint(at.x-side*(.34f+.045f*beat.travel),at.y+side*(.055f-.06f*beat.lift))
            CareSceneAction.PET -> CarePoint(at.x+side*.05f*wave,at.y-side*.12f)
            CareSceneAction.CLEAN -> CarePoint(at.x+side*.12f*wave,at.y)
            CareSceneAction.MEDICINE -> {
                amount=1f-p
                CareSpoonGeometry.originAt(at,size)
            }
            CareSceneAction.REST -> error("Branch drawn behind Moki")
        }
        props.draw(c,action,tool.x,tool.y,size,amount,MOKI)
        return key
    }
}
