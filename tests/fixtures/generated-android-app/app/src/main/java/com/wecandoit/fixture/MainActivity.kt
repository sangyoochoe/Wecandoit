package com.wecandoit.fixture

import android.app.Activity
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {
    private lateinit var input: EditText
    private lateinit var emptyState: TextView
    private lateinit var count: TextView
    private lateinit var list: LinearLayout
    private var itemCount = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(40, 48, 40, 32)
        }
        root.addView(TextView(this).apply {
            text = "할 일 관리"
            textSize = 26f
            contentDescription = "할 일 관리"
        })
        input = EditText(this).apply {
            id = R.id.todo_input
            hint = "할 일을 입력하세요"
            setSingleLine(true)
        }
        root.addView(input, LinearLayout.LayoutParams(-1, -2))
        root.addView(Button(this).apply {
            id = R.id.add_button
            text = "추가"
            setOnClickListener { addTodo() }
        }, LinearLayout.LayoutParams(-1, -2))
        count = TextView(this).apply { id = R.id.todo_count; text = "할 일 0개" }
        root.addView(count)
        emptyState = TextView(this).apply {
            id = R.id.empty_state
            text = "등록된 할 일이 없습니다"
        }
        root.addView(emptyState)
        list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        root.addView(list)
        setContentView(root)
    }

    private fun addTodo() {
        val value = input.text.toString().trim()
        if (value.isEmpty()) {
            input.error = "할 일을 입력하세요"
            return
        }
        list.addView(TextView(this).apply {
            text = value
            textSize = 18f
            contentDescription = "할 일: $value"
            setPadding(0, 12, 0, 12)
        })
        input.text.clear()
        itemCount += 1
        count.text = "할 일 ${itemCount}개"
        emptyState.visibility = View.GONE
    }
}
