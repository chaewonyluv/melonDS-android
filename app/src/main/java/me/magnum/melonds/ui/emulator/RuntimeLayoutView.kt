package me.magnum.melonds.ui.emulator

import android.animation.ValueAnimator
import android.graphics.Canvas
import android.view.MotionEvent
import android.view.View
import android.graphics.Rect
import android.widget.ImageView
import android.content.Context
import android.util.AttributeSet
import androidx.core.view.isGone
import androidx.core.view.isVisible
import dagger.hilt.android.AndroidEntryPoint
import me.magnum.melonds.common.vibration.TouchVibrator
import me.magnum.melonds.domain.model.Input
import me.magnum.melonds.domain.model.input.SoftInputBehaviour
import me.magnum.melonds.domain.model.layout.LayoutComponent
import me.magnum.melonds.ui.common.LayoutView
import me.magnum.melonds.ui.emulator.input.ButtonsInputHandler
import me.magnum.melonds.ui.emulator.input.DpadInputHandler
import me.magnum.melonds.ui.emulator.input.FeedbackInputHandler
import me.magnum.melonds.ui.emulator.input.FrontendInputHandler
import me.magnum.melonds.ui.emulator.input.IInputListener
import me.magnum.melonds.ui.emulator.input.SingleButtonInputHandler
import me.magnum.melonds.ui.emulator.input.TouchscreenInputHandler
import me.magnum.melonds.ui.emulator.input.view.ToggleableImageView
import me.magnum.melonds.ui.emulator.model.ConnectedControllersState
import me.magnum.melonds.ui.emulator.model.RuntimeInputLayoutConfiguration
import me.magnum.melonds.ui.layouteditor.model.LayoutTarget
import javax.inject.Inject
import kotlin.math.abs
import kotlin.math.hypot

@AndroidEntryPoint
class RuntimeLayoutView(context: Context, attrs: AttributeSet? = null) : LayoutView(context, attrs) {

    @Inject
    lateinit var touchVibrator: TouchVibrator

    private var currentRuntimeLayout: RuntimeInputLayoutConfiguration? = null
    private var frontendInputHandler: IInputListener? = null
    private var systemInputHandler: IInputListener? = null
    private var isSoftInputVisible = true
    private var areScreensSwapped = false
    private var connectedControllersState: ConnectedControllersState = ConnectedControllersState.NoControllers

    private var isMainScreenTarget = true
    private var hasCustomBackground = false
    private val skinBackground = DsSkinBackground(context)

    private val preferences = context.getSharedPreferences("mi_app", Context.MODE_PRIVATE)

    /** Verdadero si se usa el joystick en lugar de la cruceta. */
    var isJoystickEnabled = preferences.getBoolean("joystick", false)
        private set

    init {
        setWillNotDraw(false)
    }

    fun toggleJoystick() {
        isJoystickEnabled = !isJoystickEnabled
        preferences.edit().putBoolean("joystick", isJoystickEnabled).apply()
        applyDirectionSkin()
        updateInputs()
    }

    private fun applyDirectionSkin() {
        val kind = if (isJoystickEnabled) DsSkinDrawable.Kind.JOYSTICK else DsSkinDrawable.Kind.DPAD
        (getLayoutComponentView(LayoutComponent.DPAD)?.view as? ImageView)?.setImageDrawable(DsSkinDrawable(context, kind))
    }

    /** Si el usuario eligio su propio fondo, la skin no lo tapa. */
    fun setHasCustomBackground(value: Boolean) {
        hasCustomBackground = value
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (currentRuntimeLayout == null || !isMainScreenTarget || hasCustomBackground) return

        val screens = listOfNotNull(
            getLayoutComponentView(LayoutComponent.TOP_SCREEN)?.view,
            getLayoutComponentView(LayoutComponent.BOTTOM_SCREEN)?.view,
        ).map { Rect(it.left, it.top, it.right, it.bottom) }
        if (screens.isEmpty()) return

        skinBackground.draw(canvas, width, height, screens)
        // Unos 30 cuadros por segundo bastan para las particulas y no frenan al emulador
        postInvalidateDelayed(33)
    }

    private fun applySkin() {
        applyDirectionSkin()
        listOf(
            LayoutComponent.BUTTONS to DsSkinDrawable.Kind.BUTTONS,
            LayoutComponent.BUTTON_L to DsSkinDrawable.Kind.L,
            LayoutComponent.BUTTON_R to DsSkinDrawable.Kind.R,
            LayoutComponent.BUTTON_SELECT to DsSkinDrawable.Kind.SELECT,
            LayoutComponent.BUTTON_START to DsSkinDrawable.Kind.START,
            LayoutComponent.BUTTON_PAUSE to DsSkinDrawable.Kind.PAUSE,
            LayoutComponent.BUTTON_SWAP_SCREENS to DsSkinDrawable.Kind.SWAP,
            LayoutComponent.BUTTON_HINGE to DsSkinDrawable.Kind.LID,
            LayoutComponent.BUTTON_TOGGLE_SOFT_INPUT to DsSkinDrawable.Kind.TOUCH,
            LayoutComponent.BUTTON_MICROPHONE_TOGGLE to DsSkinDrawable.Kind.MIC,
            LayoutComponent.BUTTON_FAST_FORWARD_TOGGLE to DsSkinDrawable.Kind.FAST_FORWARD,
        ).forEach { (component, kind) ->
            (getLayoutComponentView(component)?.view as? ImageView)?.setImageDrawable(DsSkinDrawable(context, kind))
        }
    }

    fun setFrontendInputHandler(frontendInputHandler: FrontendInputHandler) {
        this.frontendInputHandler = frontendInputHandler
        updateInputs()
    }

    fun setSystemInputHandler(systemInputHandler: IInputListener) {
        this.systemInputHandler = systemInputHandler
        updateInputs()
    }

    fun setConnectedControllersState(state: ConnectedControllersState) {
        connectedControllersState = state
        updateVisibility()
    }

    fun toggleSoftInputVisibility() {
        isSoftInputVisible = !isSoftInputVisible
        setLayoutComponentToggleState(LayoutComponent.BUTTON_TOGGLE_SOFT_INPUT, isSoftInputVisible)
        updateVisibility()
    }

    fun swapScreens() {
        areScreensSwapped = !areScreensSwapped
        updateScreenInputs()
    }

    fun areScreensSwapped(): Boolean {
        return areScreensSwapped
    }

    fun setLayoutComponentToggleState(layoutComponent: LayoutComponent, isEnabled: Boolean) {
        val toggleableImageView = getLayoutComponentView(layoutComponent)?.view as? ToggleableImageView ?: return
        val skin = toggleableImageView.drawable as? DsSkinDrawable
        if (skin != null) {
            skin.active = isEnabled
        } else {
            toggleableImageView.setToggleState(isEnabled)
        }
    }

    fun instantiateLayout(runtimeLayout: RuntimeInputLayoutConfiguration, layoutTarget: LayoutTarget) {
        currentRuntimeLayout = runtimeLayout
        isMainScreenTarget = layoutTarget == LayoutTarget.MAIN_SCREEN
        instantiateLayout(runtimeLayout.layout, layoutTarget)
        applySkin()
        invalidate()
        updateInputs()
        updateVisibility()
        setLayoutComponentToggleState(LayoutComponent.BUTTON_TOGGLE_SOFT_INPUT, isSoftInputVisible)
    }

    private fun updateInputs() {
        val currentRuntimeLayout = currentRuntimeLayout
        if (currentRuntimeLayout == null) {
            isGone = true
            return
        }

        isVisible = true
        val inputAlpha = currentRuntimeLayout.softInputOpacity / 100f

        val enableHapticFeedback = currentRuntimeLayout.isHapticFeedbackEnabled
        systemInputHandler?.let {
            val directionHandler = if (isJoystickEnabled) {
                JoystickInputHandler(it, enableHapticFeedback, touchVibrator)
            } else {
                DpadInputHandler(it, enableHapticFeedback, touchVibrator)
            }
            getLayoutComponentView(LayoutComponent.DPAD)?.view?.setOnTouchListener(directionHandler)
            getLayoutComponentView(LayoutComponent.BUTTONS)?.view?.setOnTouchListener(ButtonsInputHandler(it, enableHapticFeedback, touchVibrator))
            getLayoutComponentView(LayoutComponent.BUTTON_L)?.view?.setOnTouchListener(SingleButtonInputHandler(it, Input.L, enableHapticFeedback, touchVibrator))
            getLayoutComponentView(LayoutComponent.BUTTON_R)?.view?.setOnTouchListener(SingleButtonInputHandler(it, Input.R, enableHapticFeedback, touchVibrator))
            getLayoutComponentView(LayoutComponent.BUTTON_SELECT)?.view?.setOnTouchListener(SingleButtonInputHandler(it, Input.SELECT, enableHapticFeedback, touchVibrator))
            getLayoutComponentView(LayoutComponent.BUTTON_START)?.view?.setOnTouchListener(SingleButtonInputHandler(it, Input.START, enableHapticFeedback, touchVibrator))
            getLayoutComponentView(LayoutComponent.BUTTON_HINGE)?.view?.setOnTouchListener(SingleButtonInputHandler(it, Input.HINGE, enableHapticFeedback, touchVibrator))
        }
        frontendInputHandler?.let {
            getLayoutComponentView(LayoutComponent.BUTTON_RESET)?.view?.setOnTouchListener(SingleButtonInputHandler(it, Input.RESET, enableHapticFeedback, touchVibrator))
            getLayoutComponentView(LayoutComponent.BUTTON_PAUSE)?.view?.setOnTouchListener(SingleButtonInputHandler(it, Input.PAUSE, enableHapticFeedback, touchVibrator))
            getLayoutComponentView(LayoutComponent.BUTTON_FAST_FORWARD_TOGGLE)?.view?.setOnTouchListener(SingleButtonInputHandler(it, Input.FAST_FORWARD, enableHapticFeedback, touchVibrator))
            getLayoutComponentView(LayoutComponent.BUTTON_MICROPHONE_TOGGLE)?.view?.setOnTouchListener(SingleButtonInputHandler(it, Input.MICROPHONE, enableHapticFeedback, touchVibrator))
            getLayoutComponentView(LayoutComponent.BUTTON_TOGGLE_SOFT_INPUT)?.view?.setOnTouchListener(SingleButtonInputHandler(it, Input.TOGGLE_SOFT_INPUT, enableHapticFeedback, touchVibrator))
            getLayoutComponentView(LayoutComponent.BUTTON_SWAP_SCREENS)?.view?.setOnTouchListener(SingleButtonInputHandler(it, Input.SWAP_SCREENS, enableHapticFeedback, touchVibrator))
            getLayoutComponentView(LayoutComponent.BUTTON_QUICK_SAVE)?.view?.setOnTouchListener(SingleButtonInputHandler(it, Input.QUICK_SAVE, enableHapticFeedback, touchVibrator))
            getLayoutComponentView(LayoutComponent.BUTTON_QUICK_LOAD)?.view?.setOnTouchListener(SingleButtonInputHandler(it, Input.QUICK_LOAD, enableHapticFeedback, touchVibrator))
            getLayoutComponentView(LayoutComponent.BUTTON_REWIND)?.view?.setOnTouchListener(SingleButtonInputHandler(it, Input.REWIND, enableHapticFeedback, touchVibrator))
        }

        getLayoutComponentViews().forEach {
            if (!it.component.isScreen()) {
                it.view.apply {
                    // Los botones de la skin ya son translucidos, por eso se ven al doble de la opacidad elegida
                    val skinned = (this as? ImageView)?.drawable is DsSkinDrawable
                    alpha = if (skinned) (inputAlpha * 2f).coerceAtMost(1f) else inputAlpha
                }
            }
        }

        updateScreenInputs()
    }

    private fun updateScreenInputs() {
        val (touchScreenComponent, nonTouchScreenComponent) = if (areScreensSwapped) {
            LayoutComponent.TOP_SCREEN to LayoutComponent.BOTTOM_SCREEN
        } else {
            LayoutComponent.BOTTOM_SCREEN to LayoutComponent.TOP_SCREEN
        }
        systemInputHandler?.let {
            getLayoutComponentView(touchScreenComponent)?.view?.setOnTouchListener(TouchscreenInputHandler(it))
        }
        getLayoutComponentView(nonTouchScreenComponent)?.view?.setOnTouchListener(null)
    }

    private fun updateVisibility() {
        val currentConnectedControllersState = connectedControllersState
        var hiddenComponents = when(currentRuntimeLayout?.softInputBehaviour) {
            SoftInputBehaviour.ALWAYS_VISIBLE -> emptyList()
            SoftInputBehaviour.HIDE_SYSTEM_BUTTONS_WHEN_CONTROLLERS_CONNECTED, null -> {
                when(currentConnectedControllersState) {
                    ConnectedControllersState.NoControllers -> emptyList()
                    is ConnectedControllersState.ControllersConnected -> listOf(
                        LayoutComponent.BUTTONS,
                        LayoutComponent.DPAD,
                        LayoutComponent.BUTTON_L,
                        LayoutComponent.BUTTON_R,
                        LayoutComponent.BUTTON_START,
                        LayoutComponent.BUTTON_SELECT
                    )
                }
            }
            SoftInputBehaviour.HIDE_ALL_BUTTONS_ASSIGNED_TO_CONNECTED_CONTROLLERS -> when(currentConnectedControllersState) {
                ConnectedControllersState.NoControllers -> emptyList()
                is ConnectedControllersState.ControllersConnected -> {
                    LayoutComponent.entries.filter {
                        // The component can be hidden if all matching inputs are assigned to connected controllers
                        it.matchingInputs.all {
                            currentConnectedControllersState.assignedInputs.contains(it)
                        }
                    }
                }
            }
            SoftInputBehaviour.ALWAYS_INVISIBLE -> LayoutComponent.entries.toList()
        }

        if (!isSoftInputVisible) {
            // Hide everything except the soft input toggle button if it was not already hidden by the soft input behaviour logic
            hiddenComponents = if (hiddenComponents.contains(LayoutComponent.BUTTON_TOGGLE_SOFT_INPUT)) {
                LayoutComponent.entries.toList()
            } else {
                LayoutComponent.entries.toList().filter { it != LayoutComponent.BUTTON_TOGGLE_SOFT_INPUT}
            }
        }

        val visibleComponents = LayoutComponent.entries.filter { !hiddenComponents.contains(it) }

        hiddenComponents.forEach { component ->
            if (!component.isScreen()) {
                getLayoutComponentView(component)?.view?.isVisible = false
            }
        }
        visibleComponents.forEach { component ->
            if (!component.isScreen()) {
                getLayoutComponentView(component)?.view?.isVisible = true
            }
        }
    }
}
/** Joystick: la palanca sigue al dedo y pulsa las direcciones de la cruceta, incluidas las diagonales. */
private class JoystickInputHandler(
    inputListener: IInputListener,
    enableHapticFeedback: Boolean,
    touchVibrator: TouchVibrator,
) : FeedbackInputHandler(inputListener, enableHapticFeedback, touchVibrator) {

    private val pressed = mutableSetOf<Input>()
    private var pointerId = MotionEvent.INVALID_POINTER_ID
    private var knobX = 0f
    private var knobY = 0f
    private var returnAnimation: ValueAnimator? = null

    override fun onTouch(v: View, event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                if (pointerId == MotionEvent.INVALID_POINTER_ID) {
                    returnAnimation?.cancel()
                    pointerId = event.getPointerId(event.actionIndex)
                    follow(v, event.getX(event.actionIndex), event.getY(event.actionIndex))
                }
            }
            MotionEvent.ACTION_MOVE -> {
                val index = event.findPointerIndex(pointerId)
                if (index >= 0) follow(v, event.getX(index), event.getY(index))
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                if (event.getPointerId(event.actionIndex) == pointerId) release(v)
            }
            MotionEvent.ACTION_CANCEL -> release(v)
        }
        return true
    }

    private fun follow(view: View, touchX: Float, touchY: Float) {
        val size = minOf(view.width, view.height).toFloat()
        if (size <= 0f) return

        var x = (touchX - view.width / 2f) / (size * 0.32f)
        var y = (touchY - view.height / 2f) / (size * 0.32f)
        val length = hypot(x, y)
        if (length > 1f) {
            x /= length
            y /= length
        }
        move(view, x, y)

        val directions = mutableSetOf<Input>()
        if (hypot(x, y) > 0.3f) {
            // 0.38 deja ocho zonas iguales: cuatro rectas y cuatro diagonales
            val threshold = 0.38f * hypot(x, y)
            if (abs(x) > threshold) directions.add(if (x > 0f) Input.RIGHT else Input.LEFT)
            if (abs(y) > threshold) directions.add(if (y > 0f) Input.DOWN else Input.UP)
        }
        press(view, directions)
    }

    private fun press(view: View, directions: Set<Input>) {
        val released = pressed - directions
        val added = directions - pressed
        released.forEach { inputListener.onKeyReleased(it) }
        added.forEach { inputListener.onKeyPress(it) }
        pressed.removeAll(released)
        pressed.addAll(added)

        if (added.isNotEmpty()) {
            performHapticFeedback(view, HapticFeedbackType.KEY_PRESS)
        } else if (released.isNotEmpty()) {
            performHapticFeedback(view, HapticFeedbackType.KEY_RELEASE)
        }
    }

    private fun move(view: View, x: Float, y: Float) {
        knobX = x
        knobY = y
        ((view as? ImageView)?.drawable as? DsSkinDrawable)?.moveKnob(x, y)
    }

    private fun release(view: View) {
        pointerId = MotionEvent.INVALID_POINTER_ID
        press(view, emptySet())

        // La palanca regresa sola al centro
        val startX = knobX
        val startY = knobY
        returnAnimation = ValueAnimator.ofFloat(1f, 0f).apply {
            duration = 110
            addUpdateListener {
                val amount = it.animatedValue as Float
                move(view, startX * amount, startY * amount)
            }
            start()
        }
    }
}
