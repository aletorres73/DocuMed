package com.example.documed.util

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import com.example.documed.domain.model.AccountMovement
import com.example.documed.domain.model.Client
import com.example.documed.domain.model.MovementType
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object PdfGenerator {

    fun generateAccountPdf(
        context: Context,
        client: Client,
        movements: List<AccountMovement>,
        currentBalance: Double
    ): File? {
        val pdfDocument = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create() // A4 size
        val page = pdfDocument.startPage(pageInfo)

        val canvas: Canvas = page.canvas
        val paint = Paint()
        
        // Title
        paint.textSize = 24f
        paint.color = Color.BLACK
        paint.isFakeBoldText = true
        canvas.drawText("Estado de Cuenta", 50f, 50f, paint)

        // Client Info
        paint.textSize = 16f
        paint.isFakeBoldText = false
        canvas.drawText("Cliente: ${client.fullName}", 50f, 90f, paint)
        canvas.drawText("DNI/ID: ${client.identification}", 50f, 115f, paint)
        canvas.drawText("Fecha de emisión: ${SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()).format(Date())}", 50f, 140f, paint)

        // Balance Summary
        paint.textSize = 18f
        paint.isFakeBoldText = true
        when {
            currentBalance > 0 -> {
                paint.color = Color.RED
                canvas.drawText("SALDO PENDIENTE (DEUDA): $${String.format(Locale.getDefault(), "%.2f", currentBalance)}", 50f, 180f, paint)
            }
            currentBalance < 0 -> {
                paint.color = Color.rgb(46, 125, 50) // Green
                canvas.drawText("SALDO A FAVOR (CRÉDITO): $${String.format(Locale.getDefault(), "%.2f", Math.abs(currentBalance))}", 50f, 180f, paint)
            }
            else -> {
                paint.color = Color.rgb(46, 125, 50) // Green
                canvas.drawText("ESTADO DE CUENTA: AL DÍA ($0.00)", 50f, 180f, paint)
            }
        }

        // Table Header
        paint.color = Color.BLACK
        paint.textSize = 13f
        paint.isFakeBoldText = true
        var yPos = 230f
        canvas.drawText("Fecha", 50f, yPos, paint)
        canvas.drawText("Concepto / Estado", 140f, yPos, paint)
        canvas.drawText("Monto", 460f, yPos, paint)
        
        yPos += 10f
        canvas.drawLine(50f, yPos, 545f, yPos, paint)
        yPos += 20f

        paint.isFakeBoldText = false
        val dateFormat = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())

        for (mov in movements) {
            val isCharge = mov.type == MovementType.CHARGE
            
            canvas.drawText(dateFormat.format(Date(mov.date)), 50f, yPos, paint)
            
            val statusLabel = if (isCharge) {
                when (mov.status) {
                    "PAID" -> " [PAGADO]"
                    "PARTIAL" -> " [PARCIAL $${mov.paidAmount.toInt()}/$${mov.amount.toInt()}]"
                    else -> " [PENDIENTE]"
                }
            } else ""

            val fullConcept = mov.concept + statusLabel
            val conceptText = if (fullConcept.length > 32) fullConcept.take(29) + "..." else fullConcept
            canvas.drawText(conceptText, 140f, yPos, paint)
            
            if (isCharge) {
                paint.color = Color.RED
                canvas.drawText("+$${mov.amount.toInt()}", 460f, yPos, paint)
            } else {
                paint.color = Color.rgb(46, 125, 50)
                canvas.drawText("-$${mov.amount.toInt()}", 460f, yPos, paint)
            }
            
            paint.color = Color.BLACK
            yPos += 25f

            if (yPos > 800f) {
                canvas.drawText("... (Continúa en siguiente página)", 50f, yPos, paint)
                break
            }
        }

        pdfDocument.finishPage(page)

        val pdfDir = File(context.cacheDir, "pdfs")
        if (!pdfDir.exists()) {
            pdfDir.mkdirs()
        }
        val file = File(pdfDir, "Estado_Cuenta_${client.fullName.replace(" ", "_")}.pdf")
        return try {
            pdfDocument.writeTo(FileOutputStream(file))
            pdfDocument.close()
            file
        } catch (e: Exception) {
            e.printStackTrace()
            pdfDocument.close()
            null
        }
    }
}
