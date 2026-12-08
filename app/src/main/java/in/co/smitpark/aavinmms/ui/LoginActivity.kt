package `in`.co.smitpark.aavinmms.ui

import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import `in`.co.smitpark.aavinmms.data.SessionManager
import `in`.co.smitpark.aavinmms.databinding.ActivityLoginBinding
import `in`.co.smitpark.aavinmms.model.LoginRequest
import `in`.co.smitpark.aavinmms.network.ApiClient
import kotlinx.coroutines.launch

class LoginActivity : AppCompatActivity() {

    private lateinit var binding: ActivityLoginBinding
    private lateinit var session: SessionManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        session = SessionManager(this)
        if (session.isLoggedIn()) {
            startActivity(Intent(this, MainActivity::class.java))
            finish()
            return
        }

        binding = ActivityLoginBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.btnLogin.setOnClickListener { doLogin() }
        binding.btnOpenRegister.setOnClickListener {
            startActivity(Intent(this, OpenRegisterActivity::class.java))
        }
    }

    private fun doLogin() {
        val u = binding.etUsername.text?.toString()?.trim().orEmpty()
        val p = binding.etPassword.text?.toString().orEmpty()
        if (u.isEmpty() || p.isEmpty()) {
            showError("Please enter both username and password.")
            return
        }

        binding.tvError.visibility = View.GONE
        binding.btnLogin.isEnabled = false
        binding.progressLogin.visibility = View.VISIBLE

        lifecycleScope.launch {
            try {
                val api = ApiClient.create(this@LoginActivity)
                val res = api.login(LoginRequest(u, p))
                val body = res.body()
                if (res.isSuccessful && body != null && body.ok && !body.token.isNullOrBlank() && body.user != null) {
                    session.saveSession(
                        token = body.token,
                        fullName = body.user.fullName,
                        username = body.user.username,
                        role = body.user.role,
                        expiresInSec = body.expiresIn
                    )
                    startActivity(Intent(this@LoginActivity, MainActivity::class.java))
                    finish()
                } else {
                    showError(body?.error ?: "Invalid username or password (HTTP ${res.code()}).")
                }
            } catch (e: Exception) {
                showError("Connection error: ${e.localizedMessage ?: "Check internet"}")
            } finally {
                binding.btnLogin.isEnabled = true
                binding.progressLogin.visibility = View.GONE
            }
        }
    }

    private fun showError(msg: String) {
        binding.tvError.text = msg
        binding.tvError.visibility = View.VISIBLE
    }
}
