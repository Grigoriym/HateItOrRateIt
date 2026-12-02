package com.grappim.hateitorrateit.e2e

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.grappim.hateitorrateit.strings.RString
import com.grappim.hateitorrateit.ui.screens.main.MainActivity
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class KeyboardInsetsE2ETest {

    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    private val robot = AppRobot(rule)

    @Test
    fun createButtonStaysAboveSoftKeyboard() {
        robot.openNewProduct()
        robot.textField(RString.name_obligatory).performClick()

        val keyboardTop = robot.waitForSoftKeyboardSettled()

        val create = rule.onNodeWithText(robot.string(RString.create))
        create.assertIsDisplayed()
        val createBottom = create.fetchSemanticsNode().boundsInWindow.bottom
        assertTrue(
            "Create bottom $createBottom is below the keyboard top $keyboardTop",
            createBottom <= keyboardTop
        )
    }
}
