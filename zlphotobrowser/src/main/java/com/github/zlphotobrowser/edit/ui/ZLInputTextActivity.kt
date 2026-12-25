package com.github.zlphotobrowser.edit.ui

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import androidx.appcompat.app.AppCompatActivity
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updateLayoutParams
import coil.load
import com.github.zlphotobrowser.databinding.ZlEditActivityInputTextBinding
import com.github.zlphotobrowser.edit.widget.ZLInputTextStyle

/** 全屏文字输入。 */
class ZLInputTextActivity : AppCompatActivity() {
    private lateinit var binding: ZlEditActivityInputTextBinding
    private var colors: IntArray = intArrayOf(Color.WHITE)
    private var selectedColor: Int = Color.WHITE
    private var textStyle: ZLInputTextStyle = ZLInputTextStyle.NORMAL
    private var refreshColors: ((Int) -> Unit)? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        binding = ZlEditActivityInputTextBinding.inflate(layoutInflater)
        setContentView(binding.root)
        colors = intent.getIntArrayExtra(EXTRA_COLORS) ?: intArrayOf(Color.WHITE)
        selectedColor = intent.getIntExtra(EXTRA_COLOR, colors.firstOrNull() ?: Color.WHITE)
        textStyle = ZLInputTextStyle.fromName(intent.getStringExtra(EXTRA_STYLE))
        bindChrome()
        bindColors()
        bindStyleButton()
        intent.getParcelableExtra<Uri>(EXTRA_BG_URI)?.let { binding.bgImage.load(it) }
        val initial = intent.getStringExtra(EXTRA_TEXT).orEmpty()
        binding.etText.setText(initial)
        binding.etText.setSelection(initial.length)
        binding.etText.bindStyle(selectedColor, textStyle)
        binding.etText.maxWidth = (resources.displayMetrics.widthPixels - dp(40)).coerceAtLeast(dp(120))
        binding.etText.post { showKeyboard() }
    }

    /** 文字输入布局。 */
    private fun bindChrome() {
        binding.btnCancel.setOnClickListener { finish() }
        binding.btnConfirm.setOnClickListener { confirm() }
        binding.textArea.setOnClickListener { showKeyboard() }
        binding.etText.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                confirm()
                true
            } else {
                false
            }
        }
        ViewCompat.setOnApplyWindowInsetsListener(binding.content) { _, insets ->
            val sys = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            val ime = insets.getInsets(WindowInsetsCompat.Type.ime())
            binding.content.setPadding(0, sys.top, 0, 0)
            // 工具栏避开键盘。
            binding.toolView.updateLayoutParams<ConstraintLayout.LayoutParams> {
                bottomMargin = maxOf(ime.bottom, sys.bottom)
            }
            insets
        }
    }

    /** 底栏色点。 */
    private fun bindColors() {
        refreshColors = ZLColorDotBar.bind(
            context = this,
            row = binding.colorRow,
            colors = colors.toList(),
            density = resources.displayMetrics.density,
            onColor = { color ->
                selectedColor = color
                binding.etText.bindStyle(selectedColor, textStyle)
                refreshColors?.invoke(color)
            },
        )
        refreshColors?.invoke(selectedColor)
    }

    /** T 按钮循环切换样式。 */
    private fun bindStyleButton() {
        refreshStyleIcon()
        binding.btnTextStyle.setOnClickListener {
            textStyle = textStyle.next()
            refreshStyleIcon()
            binding.etText.bindStyle(selectedColor, textStyle)
        }
    }

    private fun refreshStyleIcon() {
        binding.btnTextStyle.setImageResource(textStyle.iconRes())
    }

    /** 弹出软键盘并聚焦输入。 */
    private fun showKeyboard() {
        binding.etText.requestFocus()
        val imm = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager
        imm.showSoftInput(binding.etText, InputMethodManager.SHOW_IMPLICIT)
    }

    /** 确认回传文案/颜色/样式。 */
    private fun confirm() {
        val text = binding.etText.text?.toString().orEmpty()
        setResult(
            Activity.RESULT_OK,
            Intent().apply {
                putExtra(EXTRA_TEXT, text)
                putExtra(EXTRA_COLOR, selectedColor)
                putExtra(EXTRA_STYLE, textStyle.name)
            },
        )
        finish()
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    companion object {
        const val EXTRA_BG_URI = "extra_bg_uri"
        const val EXTRA_COLORS = "extra_colors"
        const val EXTRA_TEXT = "extra_text"
        const val EXTRA_COLOR = "extra_color"
        const val EXTRA_STYLE = "extra_style"

        /** 构建全屏文字输入 Intent。 */
        fun intent(
            activity: Activity,
            bgUri: Uri?,
            colors: List<Int>,
            text: String = "",
            color: Int = Color.WHITE,
            style: ZLInputTextStyle = ZLInputTextStyle.NORMAL,
        ): Intent =
            Intent(activity, ZLInputTextActivity::class.java).apply {
                if (bgUri != null) putExtra(EXTRA_BG_URI, bgUri)
                putExtra(EXTRA_COLORS, colors.toIntArray())
                putExtra(EXTRA_TEXT, text)
                putExtra(EXTRA_COLOR, color)
                putExtra(EXTRA_STYLE, style.name)
            }
    }
}
