package com.example.data

import android.content.Context
import com.example.R
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.domain.model.AiSignal
import com.example.domain.model.PositionStatus
import com.example.domain.model.RiskProfile
import com.example.domain.model.TradePosition
import com.example.domain.model.TradeSide
import com.example.domain.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class TradingRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("يجب تسجيل الدخول عبر Google للوصول إلى المحفظة.")

    fun observeProfile(uid: String): Flow<UserProfile?> = flow {
        require(uid.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snap ->
                    if (!snap.exists()) null
                    else snap.toObject(
                        UserProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val toLog = fsError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun ensureProfileExists(displayName: String): Result<Unit> {
        var path = "users/unknown"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            val docRef = db.collection("users").document(uid)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val safeName = displayName.trim().ifBlank { "متداول نبض" }.take(80)
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "cashBalance" to 10_000.0,
                    "initialBalance" to 10_000.0,
                    "maxRiskPerTradePct" to 1.5,
                    "maxDailyLossPct" to 5.0,
                    "defaultRiskRewardRatio" to 2.0,
                    "atrStopMultiplier" to 1.5,
                    "riskProfile" to RiskProfile.BALANCED.name,
                    "watchlistIds" to listOf("bitcoin", "ethereum", "solana"),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateRiskSettings(
        maxRiskPerTradePct: Double,
        maxDailyLossPct: Double,
        defaultRiskRewardRatio: Double,
        atrStopMultiplier: Double,
        riskProfile: RiskProfile,
    ): Result<Unit> {
        var path = "users/unknown"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            val docRef = db.collection("users").document(uid)
            val updates = mapOf(
                "maxRiskPerTradePct" to maxRiskPerTradePct.coerceIn(0.25, 10.0),
                "maxDailyLossPct" to maxDailyLossPct.coerceIn(1.0, 25.0),
                "defaultRiskRewardRatio" to defaultRiskRewardRatio.coerceIn(1.0, 10.0),
                "atrStopMultiplier" to atrStopMultiplier.coerceIn(0.5, 5.0),
                "riskProfile" to riskProfile.name,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateWatchlist(watchlistIds: List<String>): Result<Unit> {
        var path = "users/unknown"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            val bounded = watchlistIds.distinct().take(30)
            db.collection("users").document(uid).update(
                mapOf(
                    "watchlistIds" to bounded,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observePositions(uid: String): Flow<List<TradePosition>> = flow {
        require(uid.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$uid/positions"
        emitAll(
            db.collection("users").document(uid).collection("positions")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        TradePosition::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val toLog = fsError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun openPosition(
        symbol: String,
        assetId: String,
        assetName: String,
        side: TradeSide,
        entryPrice: Double,
        quantity: Double,
        notionalValue: Double,
        stopLossPrice: Double,
        takeProfitPrice: Double,
        riskAmountUsd: Double,
        riskPctOfEquity: Double,
        riskRewardRatio: Double,
        volatilityPct: Double,
        atrValue: Double,
        newCashBalance: Double,
        notes: String?,
    ): Result<Unit> {
        var path = "users/unknown/positions"
        return try {
            val uid = requireUserId()
            require(entryPrice > 0.0 && quantity > 0.0 && notionalValue > 0.0) {
                "بيانات حجم الصفقة أو السعر غير صالحة."
            }
            require(stopLossPrice > 0.0 && takeProfitPrice > 0.0) {
                "يجب تحديد وقف الخسارة وجني الأرباح بقيم موجبة."
            }
            require(newCashBalance >= 0.0) {
                "الرصيد المتاح غير كافٍ لفتح هذه الصفقة."
            }

            val userRef = db.collection("users").document(uid)
            val posRef = userRef.collection("positions").document()
            path = posRef.path

            val payload = mapOf<String, Any?>(
                "symbol" to symbol.trim().take(15),
                "assetId" to assetId.trim().take(50),
                "assetName" to assetName.trim().take(60),
                "side" to side.name,
                "status" to PositionStatus.OPEN.name,
                "entryPrice" to entryPrice,
                "quantity" to quantity,
                "notionalValue" to notionalValue,
                "stopLossPrice" to stopLossPrice,
                "takeProfitPrice" to takeProfitPrice,
                "riskAmountUsd" to riskAmountUsd.coerceAtLeast(0.0),
                "riskPctOfEquity" to riskPctOfEquity.coerceIn(0.0, 100.0),
                "riskRewardRatio" to riskRewardRatio.coerceIn(0.01, 100.0),
                "volatilityPct" to volatilityPct.coerceIn(0.0, 500.0),
                "atrValue" to atrValue.coerceAtLeast(0.0),
                "notes" to notes?.trim()?.take(400)?.takeIf { it.isNotEmpty() },
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }

            val batch = db.batch()
            batch.set(posRef, payload)
            batch.update(
                userRef,
                mapOf(
                    "cashBalance" to newCashBalance,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updatePositionRiskLevels(
        positionId: String,
        stopLossPrice: Double,
        takeProfitPrice: Double,
        riskAmountUsd: Double,
        riskPctOfEquity: Double,
        riskRewardRatio: Double,
    ): Result<Unit> {
        var path = "users/unknown/positions/$positionId"
        return try {
            val uid = requireUserId()
            require(positionId.isNotBlank()) { "Position ID must not be blank" }
            val docRef = db.collection("users").document(uid)
                .collection("positions").document(positionId)
            path = docRef.path
            docRef.update(
                mapOf(
                    "stopLossPrice" to stopLossPrice,
                    "takeProfitPrice" to takeProfitPrice,
                    "riskAmountUsd" to riskAmountUsd.coerceAtLeast(0.0),
                    "riskPctOfEquity" to riskPctOfEquity.coerceIn(0.0, 100.0),
                    "riskRewardRatio" to riskRewardRatio.coerceIn(0.01, 100.0),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun closePosition(
        position: TradePosition,
        exitPrice: Double,
        closeStatus: PositionStatus,
        currentCashBalance: Double,
    ): Result<Unit> {
        var path = "users/unknown/positions/${position.id}"
        return try {
            val uid = requireUserId()
            require(position.id.isNotBlank() && position.openState) { "الصفقة مغلقة مسبقاً." }
            require(closeStatus != PositionStatus.OPEN && exitPrice > 0.0) { "بيانات الإغلاق غير صالحة." }

            val pnl = position.unrealizedPnl(exitPrice)
            val updatedCash = (currentCashBalance + position.notionalValue + pnl).coerceAtLeast(0.0)

            val userRef = db.collection("users").document(uid)
            val posRef = userRef.collection("positions").document(position.id)
            path = posRef.path

            val batch = db.batch()
            batch.update(
                posRef,
                mapOf(
                    "status" to closeStatus.name,
                    "exitPrice" to exitPrice,
                    "realizedPnl" to pnl,
                    "closedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.update(
                userRef,
                mapOf(
                    "cashBalance" to updatedCash,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeAiSignals(uid: String): Flow<List<AiSignal>> = flow {
        require(uid.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$uid/ai_signals"
        emitAll(
            db.collection("users").document(uid).collection("ai_signals")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(25)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        AiSignal::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val toLog = fsError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun saveAiSignal(signal: AiSignal): Result<Unit> {
        var path = "users/unknown/ai_signals"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("ai_signals").document()
            path = docRef.path
            val payload = mapOf(
                "assetId" to signal.assetId.trim().take(50),
                "symbol" to signal.symbol.trim().take(15),
                "action" to signal.parsedAction.name,
                "confidence" to signal.confidence.toInt().coerceIn(0, 100),
                "summary" to signal.summary.trim().ifBlank { "تحليل فني غير متوفر" }.take(1200),
                "suggestedEntry" to signal.suggestedEntry.coerceAtLeast(0.000001),
                "suggestedStopLoss" to signal.suggestedStopLoss.coerceAtLeast(0.000001),
                "suggestedTakeProfit" to signal.suggestedTakeProfit.coerceAtLeast(0.000001),
                "volatilityLevel" to signal.parsedVolatility.name,
                "riskNote" to signal.riskNote.trim().ifBlank { "التزم بنسبة المخاطرة المحددة." }.take(600),
                "createdAt" to FieldValue.serverTimestamp(),
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteAiSignal(signalId: String): Result<Unit> {
        var path = "users/unknown/ai_signals/$signalId"
        return try {
            val uid = requireUserId()
            require(signalId.isNotBlank()) { "Signal ID must not be blank" }
            val docRef = db.collection("users").document(uid).collection("ai_signals").document(signalId)
            path = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun resetCashBalance(targetAmount: Double = 10_000.0): Result<Unit> {
        var path = "users/unknown"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            db.collection("users").document(uid).update(
                mapOf(
                    "cashBalance" to targetAmount.coerceIn(100.0, 100_000_000.0),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }
}
