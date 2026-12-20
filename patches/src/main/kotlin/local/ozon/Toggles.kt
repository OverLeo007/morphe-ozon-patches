package local.ozon

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.instructions
import app.morphe.patcher.patch.patch
import app.morphe.patcher.patch.classDefByOrNull
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.RegisterRangeInstruction
import com.android.tools.smali.dexlib2.iface.instruction.TwoRegisterInstruction

private const val PANEL = "Llocal/ozon/TogglePanel;"
private const val AB = APP + "abtool/"
private const val NET = APP + "network/abtool/"
private const val NS = AB + "AbToolNamespace;"
private const val STR = "Ljava/lang/String;"
private const val AVATAR = APP + "cabinet/profileAvatar/"

internal val ozonExtension = patch {
    extendWith("extensions/layout.mpe")
}

@Suppress("unused")
val featureTogglesPatch = patch(
    name = "Ozon interface toggles",
    description = "Добавляет в настройки пункт «Фича-тогглы». Меняет функции интерфейса на этом устройстве с возможностью сброса.",
) {
    compatibleWith(ozon)
    dependsOn(ozonExtension)
    execute {
        val create = target(APP + "OzonApplication;", "onCreate", "V")
        val parent = create.referenceIndex("Landroid/app/Application;->onCreate()V")
        check(create.instructions[parent].opcode == Opcode.INVOKE_SUPER &&
            create.implementation!!.registerCount <= 16) { "Unexpected Ozon startup" }

        // Capture the settings list via its profile header, outside the feed layout patch.
        val header = target(
            AVATAR + "presentation/ProfileAvatarViewHolder;", "<init>", "V", "Landroid/view/View;",
            APP + "composer/ComposerReferences;", AVATAR + "presentation/viewmodel/AvatarViewModel;",
            APP + "account/orders/OrderChangePreferences;", "Z",
        )
        val binding = APP + "cabinet/databinding/WidgetProfileAvatarBinding;"
        val bind = header.referenceIndex("$binding->bind(Landroid/view/View;)$binding")
        check(header.implementation!!.registerCount <= 16 &&
            header.instructions[bind].opcode == Opcode.INVOKE_STATIC) { "Profile avatar binding changed" }

        // Only intercept the boolean UI reader. The AB repository keeps Ozon's own value.
        val flag = NET + "flag/FeatureFlag;"
        val read = target(NET + "FeatureServiceImpl;", "getBooleanKey", "Z", flag)
        val feature = read.referenceIndex("${flag}->getFeatureName()$STR")
        val service = read.referenceIndex("${flag}->getServiceName()$STR")
        val call = read.referenceIndex(
            "${AB}AbToolBaseApi\$DefaultImpls;->getBoolean\$default(${AB}AbToolBaseApi;$STR$STR${NS}ILjava/lang/Object;)Z",
        )
        val code = read.instructions
        fun writes(i: Int, op: Opcode, register: Int) =
            code[i].opcode == op && (code[i] as? OneRegisterInstruction)?.registerA == register
        val args = code[call] as? RegisterRangeInstruction
        check(read.implementation!!.registerCount == 9 &&
            code[feature - 1].opcode == Opcode.IGET_OBJECT &&
            (code[feature - 1] as TwoRegisterInstruction).registerA == 1 &&
            service == feature + 2 && call == service + 5 &&
            writes(feature + 1, Opcode.MOVE_RESULT_OBJECT, 2) &&
            writes(service + 1, Opcode.MOVE_RESULT_OBJECT, 3) &&
            args?.opcode == Opcode.INVOKE_STATIC_RANGE && args.startRegister == 1 && args.registerCount == 6 &&
            call + 2 == code.lastIndex && writes(call + 1, Opcode.MOVE_RESULT, 8) &&
            writes(call + 2, Opcode.RETURN, 8)
        ) { "Unexpected Ozon boolean flag reader" }
        check(classDefByOrNull(NS)?.fields?.any { it.name == "DEFAULT" && it.type == NS } == true)
        check(classDefByOrNull(AB + "AbToolBaseApi;")?.methods?.any {
            it.name == "getBoolean" && it.returnType == "Z" &&
                it.parameterTypes.map { p -> p.toString() } == listOf(STR, STR, NS)
        } == true) { "Missing Ozon default value reader" }

        create.addInstructions(parent + 1, "invoke-static {p0}, $PANEL->init(Landroid/content/Context;)V")
        header.addInstructions(bind, "invoke-static {p1}, $PANEL->onHeader(Landroid/view/View;)V")
        read.addInstructions(
            call + 2,
            """
                invoke-static {v1, v2, v3, p1}, $PANEL->resolve(Ljava/lang/Object;$STR${STR}Z)Z
                move-result p1
            """,
        )
    }
}
