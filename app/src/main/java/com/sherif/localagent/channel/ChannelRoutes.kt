package com.sherif.localagent.channel

import com.sherif.localagent.brain.CommandRouter
import com.sherif.localagent.brain.LocalBrain
import com.sherif.localagent.memory.Routine
import com.sherif.localagent.service.CommandSource
import com.sherif.localagent.service.SlotOutcome
import com.sherif.localagent.service.TaskRunner
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.application.call
import io.ktor.server.auth.authenticate
import io.ktor.server.auth.principal
import io.ktor.server.request.receiveChannel
import io.ktor.server.response.respond
import io.ktor.server.response.respondTextWriter
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.util.pipeline.PipelineContext
import java.io.ByteArrayOutputStream
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** أجسام الطلبات والردود — JSON بس. الرموز في الـ Header بس، عمرها ما تتحط في URL. */
@Serializable
data class ErrorBody(val error: String, val details: Map<String, String> = emptyMap())

@Serializable
data class PairRequest(val code: String)

@Serializable
data class PairResponse(val token: String, val scope: String, val expires_in_seconds: Long)

@Serializable
data class CommandRequest(val text: String, val source: String? = null, val idempotency_key: String? = null)

@Serializable
data class JobBody(val id: String, val status: String, val command: String, val result: String? = null)

@Serializable
data class StatusBody(
    val mido: String,
    val brain_loaded: Boolean,
    val brain_model_present: Boolean,
    val model_path: String,
    val thermal_severe: Boolean,
    val server_address: String?,
    val channel_enabled: Boolean
)

@Serializable
data class AskRequest(val question: String)

@Serializable
data class AskResponse(val answer: String)

@Serializable
data class ModelRequest(val filename: String)

@Serializable
data class ModelResponse(val model: String, val path: String)

@Serializable
data class EscalateRequest(
    val task: String,
    val screen_state: String? = null,
    val tried: List<String> = emptyList(),
    val stuck_at: String? = null,
    val decision_needed: String? = null,
    val decision_proposal: String? = null,
    val lesson_proposal: String? = null
)

@Serializable
data class HelpRequest(val kind: String, val title: String, val content: String)

@Serializable
data class RoutineRequest(val name: String, val triggerWords: String? = null, val stepsJson: String? = null)

@Serializable
data class RoutineBody(val name: String, val triggerWords: String, val approved: Boolean)

@Serializable
data class LogBody(val task: String, val command: String, val result: String, val success: Boolean, val at: Long)

private val json = Json { ignoreUnknownKeys = true }

/** كل مسارات القناة — البورت 18780. */
fun Route.channelRoutes() {
    val server = ChannelServer

    // ——— الاقتران (من غير مصادقة — الكود نفسه هو المصادقة) ———
    post("/pair") {
        val text = call.receiveCappedText()
            ?: run {
                call.respond(HttpStatusCode.PayloadTooLarge, ErrorBody("body_too_large"))
                return@post
            }
        val req = try {
            json.decodeFromString<PairRequest>(text)
        } catch (_: Exception) {
            call.respond(HttpStatusCode.BadRequest, ErrorBody("bad_json"))
            return@post
        }
        val ip = call.request.local.remoteHost
        val token = ChannelAuth.redeemPairingCode(req.code, ip, server.db)
        if (token == null) {
            call.respond(HttpStatusCode.Unauthorized, ErrorBody("invalid_code"))
            return@post
        }
        call.respond(
            HttpStatusCode.OK,
            PairResponse(token, "read", ChannelAuth.READ_TOKEN_TTL_MS / 1000)
        )
    }

    authenticate("channel-auth") {
        get("/status") {
            call.respond(
                HttpStatusCode.OK,
                StatusBody(
                    mido = "ميدو",
                    brain_loaded = LocalBrain.isLoaded(),
                    brain_model_present = LocalBrain.isModelPresent(),
                    model_path = LocalBrain.currentModelPath(),
                    thermal_severe = ThermalGuard.isSevere(),
                    server_address = server.currentAddress(),
                    channel_enabled = ChannelState.enabled.value
                )
            )
        }

        // ——— تنفيذ أمر: 200 لو خلص في ~20 ث، 202 + job_id لو طول، 423 لو مشغول ———
        post("/command") {
            requireWrite() ?: return@post
            val text = call.receiveCappedText()
                ?: run {
                    call.respond(HttpStatusCode.PayloadTooLarge, ErrorBody("body_too_large"))
                    return@post
                }
            val req = try {
                json.decodeFromString<CommandRequest>(text)
            } catch (_: Exception) {
                call.respond(HttpStatusCode.BadRequest, ErrorBody("bad_json"))
                return@post
            }
            val command = req.text.trim()
            if (command.isEmpty()) {
                call.respond(HttpStatusCode.BadRequest, ErrorBody("empty_command"))
                return@post
            }
            if (!TaskRunner.tryLockSlot()) {
                call.respond(HttpStatusCode.Locked, ErrorBody("busy"))
                return@post
            }
            val job = ChannelJobs.create(command)
            server.serverScope.launch {
                try {
                    val route = CommandRouter.route(command)
                    val result = server.runner.runWithSlotHeld(
                        route, command, CommandSource.CHANNEL, job.id
                    )
                    ChannelJobs.complete(job.id, result)
                } catch (e: Exception) {
                    ChannelJobs.complete(job.id, "ما خلصتش — ${e.message ?: "حصلت مشكلة"}")
                } finally {
                    TaskRunner.unlockSlot()
                }
            }
            val finished = ChannelJobs.await(job.id, ChannelServer.COMMAND_WAIT_MS)
            val current = finished ?: ChannelJobs.get(job.id)
            if (current != null && current.status == ChannelJobStatus.DONE) {
                call.respond(HttpStatusCode.OK, JobBody(current.id, "done", command, current.result))
            } else {
                call.respond(
                    HttpStatusCode.Accepted,
                    JobBody(
                        job.id,
                        (current?.status ?: ChannelJobStatus.RUNNING).name.lowercase(),
                        command,
                        null
                    )
                )
            }
        }

        get("/jobs/{id}") {
            val id = call.parameters["id"]
            val job = id?.let { ChannelJobs.get(it) }
            if (job == null) {
                call.respond(HttpStatusCode.NotFound, ErrorBody("job_not_found"))
                return@get
            }
            call.respond(
                HttpStatusCode.OK,
                JobBody(job.id, job.status.name.lowercase(), job.command, job.result)
            )
        }

        get("/routines") {
            val routines = server.db.routineDao().allRoutines().first()
            call.respond(
                HttpStatusCode.OK,
                routines.map { RoutineBody(it.name, it.triggerWords, it.approved) }
            )
        }

        post("/routines") {
            requireWrite() ?: return@post
            val text = call.receiveCappedText()
                ?: run {
                    call.respond(HttpStatusCode.PayloadTooLarge, ErrorBody("body_too_large"))
                    return@post
                }
            val req = try {
                json.decodeFromString<RoutineRequest>(text)
            } catch (_: Exception) {
                call.respond(HttpStatusCode.BadRequest, ErrorBody("bad_json"))
                return@post
            }
            if (req.name.isBlank()) {
                call.respond(HttpStatusCode.BadRequest, ErrorBody("empty_name"))
                return@post
            }
            // الروتين بيتحفظ غير معتمد — مبيشتغلش لحد ما شريف يعتمده من التطبيق.
            server.db.routineDao().insert(
                Routine(
                    name = req.name.trim(),
                    triggerWords = req.triggerWords ?: "",
                    stepsJson = req.stepsJson ?: "[]",
                    approved = false
                )
            )
            call.respond(
                HttpStatusCode.Created,
                RoutineBody(req.name.trim(), req.triggerWords ?: "", false)
            )
        }

        // ——— سؤال حر للمخ: لازم يعدي على نفس الـ slot الواحد (سياقات llama.cpp مش آمنة للخيوط) ———
        post("/brain/ask") {
            requireWrite() ?: return@post
            if (ThermalGuard.isSevere()) {
                call.respond(HttpStatusCode.ServiceUnavailable, ErrorBody("thermal_severe"))
                return@post
            }
            val text = call.receiveCappedText()
                ?: run {
                    call.respond(HttpStatusCode.PayloadTooLarge, ErrorBody("body_too_large"))
                    return@post
                }
            val req = try {
                json.decodeFromString<AskRequest>(text)
            } catch (_: Exception) {
                call.respond(HttpStatusCode.BadRequest, ErrorBody("bad_json"))
                return@post
            }
            if (req.question.isBlank()) {
                call.respond(HttpStatusCode.BadRequest, ErrorBody("empty_question"))
                return@post
            }
            val outcome: SlotOutcome<String?>? = withTimeoutOrNull(ChannelServer.HANDLER_TIMEOUT_MS) {
                TaskRunner.withSlot { LocalBrain.ask(req.question) }
            }
            when (outcome) {
                null ->
                    call.respond(HttpStatusCode.GatewayTimeout, ErrorBody("brain_timeout"))
                SlotOutcome.Busy ->
                    call.respond(HttpStatusCode.Locked, ErrorBody("busy"))
                is SlotOutcome.Taken<String?> -> {
                    val answer = outcome.value
                    if (answer == null) {
                        call.respond(HttpStatusCode.ServiceUnavailable, ErrorBody("brain_unavailable"))
                    } else {
                        call.respond(HttpStatusCode.OK, AskResponse(answer))
                    }
                }
            }
        }

        // ——— تبديل ملف النموذج: اسم ملف بس، جوه مجلد models — فحص canonical-path بيمنع الهروب ———
        post("/brain/model") {
            requireWrite() ?: return@post
            val text = call.receiveCappedText()
                ?: run {
                    call.respond(HttpStatusCode.PayloadTooLarge, ErrorBody("body_too_large"))
                    return@post
                }
            val req = try {
                json.decodeFromString<ModelRequest>(text)
            } catch (_: Exception) {
                call.respond(HttpStatusCode.BadRequest, ErrorBody("bad_json"))
                return@post
            }
            if (req.filename.isBlank()) {
                call.respond(HttpStatusCode.BadRequest, ErrorBody("empty_filename"))
                return@post
            }
            val modelsDir = File(server.appContext.filesDir, "models").canonicalFile
            val target = try {
                File(modelsDir, req.filename).canonicalFile
            } catch (_: Exception) {
                call.respond(HttpStatusCode.BadRequest, ErrorBody("invalid_filename"))
                return@post
            }
            if (!target.path.startsWith(modelsDir.path + File.separator)) {
                call.respond(HttpStatusCode.BadRequest, ErrorBody("invalid_filename"))
                return@post
            }
            if (!target.isFile) {
                call.respond(HttpStatusCode.NotFound, ErrorBody("model_not_found"))
                return@post
            }
            LocalBrain.setModelFile(target)
            call.respond(HttpStatusCode.OK, ModelResponse(req.filename, target.path))
        }

        // ——— تصعيد: المحتوى جاي من برّه ومش موثوق — بيتسجل كطلب مراجعة على التليفون، ومفيش حاجة بتتنفذ ———
        post("/escalate") {
            requireWrite() ?: return@post
            val text = call.receiveCappedText()
                ?: run {
                    call.respond(HttpStatusCode.PayloadTooLarge, ErrorBody("body_too_large"))
                    return@post
                }
            val req = try {
                json.decodeFromString<EscalateRequest>(text)
            } catch (_: Exception) {
                call.respond(HttpStatusCode.BadRequest, ErrorBody("bad_json"))
                return@post
            }
            if (req.task.isBlank()) {
                call.respond(HttpStatusCode.BadRequest, ErrorBody("empty_task"))
                return@post
            }
            val job = ChannelJobs.create("تصعيد: ${req.task.take(60)}")
            ChannelJobs.setStatus(job.id, ChannelJobStatus.AWAITING_APPROVAL)
            ChannelApproval.addEscalation(job.id, req.task, req.decision_proposal, req.lesson_proposal)
            call.respond(
                HttpStatusCode.Accepted,
                JobBody(job.id, "awaiting_approval", req.task, null)
            )
        }

        // ——— عرض مساعدة: بيتحفظ بس بعد مراجعة شريف على التليفون ———
        post("/help") {
            requireWrite() ?: return@post
            val text = call.receiveCappedText()
                ?: run {
                    call.respond(HttpStatusCode.PayloadTooLarge, ErrorBody("body_too_large"))
                    return@post
                }
            val req = try {
                json.decodeFromString<HelpRequest>(text)
            } catch (_: Exception) {
                call.respond(HttpStatusCode.BadRequest, ErrorBody("bad_json"))
                return@post
            }
            if (req.title.isBlank() || req.content.isBlank()) {
                call.respond(HttpStatusCode.BadRequest, ErrorBody("empty_help"))
                return@post
            }
            if (req.kind !in setOf("lesson", "routine", "fact")) {
                call.respond(HttpStatusCode.BadRequest, ErrorBody("bad_kind"))
                return@post
            }
            val job = ChannelJobs.create("مساعدة: ${req.title.take(60)}")
            ChannelJobs.setStatus(job.id, ChannelJobStatus.AWAITING_APPROVAL)
            ChannelApproval.addHelp(job.id, req.kind, req.title, req.content)
            call.respond(
                HttpStatusCode.Accepted,
                JobBody(job.id, "awaiting_approval", req.title, null)
            )
        }

        // ——— السجلات: مع تنقيح الرموز من المخرجات ———
        get("/logs") {
            val logs = server.db.taskLogDao().recentOnce(50)
            call.respond(
                HttpStatusCode.OK,
                logs.map {
                    LogBody(
                        task = it.taskName,
                        command = redact(it.command),
                        result = redact(it.result),
                        success = it.success,
                        at = it.finishedAt
                    )
                }
            )
        }

        // ——— بث الأحداث (SSE) — من غير إضافة SSE بتاعة Ktor 3 ———
        get("/events") {
            call.respondTextWriter(ContentType.Text.EventStream, HttpStatusCode.OK) {
                try {
                    while (true) {
                        val event = withTimeoutOrNull(20_000) { ChannelEvents.flow.first() }
                        if (event == null) {
                            write(": ping\n\n")
                        } else {
                            write("data: ${json.encodeToString(event)}\n\n")
                        }
                        flush()
                    }
                } catch (_: Exception) {
                    // العميل قفل الاتصال — نهاية طبيعية للبث.
                }
            }
        }
    }
}

/**
 * تحقق من صلاحية الكتابة — رمز قراءة على مسار كتابة بياخد 403 وبيتسجل
 * طلب موافقة على التليفون (العميل بيرجع يجرب بعد الموافقة).
 */
private suspend fun PipelineContext<Unit, ApplicationCall>.requireWrite(): ChannelPrincipal? {
    val principal = call.principal<ChannelPrincipal>()
    if (principal == null) {
        call.respond(HttpStatusCode.Unauthorized, ErrorBody("unauthorized"))
        return null
    }
    if (principal.scope != ChannelScope.WRITE) {
        ChannelApproval.askWriteScope(principal.tokenHash, principal.sourceIp)
        call.respond(
            HttpStatusCode.Forbidden,
            ErrorBody("write_scope_required", mapOf("approval_pending" to "true"))
        )
        return null
    }
    return principal
}

/**
 * اقرأ جسم الطلب مع سقف 256KB — بيتفحص Content-Length الأول، وبعدين
 * بيتعدّ البايتات أثناء القراءة نفسها (مفيش جسم أكبر من السقف بيتقبل).
 */
private suspend fun ApplicationCall.receiveCappedText(): String? {
    val length = request.headers[HttpHeaders.ContentLength]?.toLongOrNull()
    if (length != null && length > ChannelServer.MAX_BODY_BYTES) return null
    val channel = receiveChannel()
    val out = ByteArrayOutputStream()
    val buf = ByteArray(8192)
    var total = 0
    while (!channel.isClosedForRead) {
        val n = channel.readAvailable(buf, 0, buf.size)
        if (n == -1) break
        total += n
        if (total > ChannelServer.MAX_BODY_BYTES) return null
        out.write(buf, 0, n)
    }
    return out.toString("UTF-8")
}

private val TOKEN_HEX_REGEX = Regex("[0-9a-fA-F]{64}")
private val BEARER_REGEX = Regex("Bearer\\s+[^\\s\"'\\\\]+")

/** نقّح أي رمز من نص — للسجلات ومخرجات /logs. */
private fun redact(text: String): String =
    BEARER_REGEX.replace(TOKEN_HEX_REGEX.replace(text, "***"), "Bearer ***")
