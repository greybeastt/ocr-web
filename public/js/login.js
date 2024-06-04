const loginBtn = document.getElementById("login.btn");
loginBtn.addEventListener("click", login);

async function login() {
  const email = document.getElementById("login.email.input").value;
  const password = document.getElementById("login.password.input").value;

  // Basic validation
  if (!email || !password) {
    // console.error("Email and password are required.");
    // alert("Email and password are required.");
    document.getElementById("emailError").innerHTML = "Email and password are required.";
    return;
  }

  // Email format validation
  const emailPattern = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;
  if (!emailPattern.test(email)) {
    // console.error("Invalid email format.");
    // alert("Please enter a valid email address.");
    document.getElementById("emailError").innerHTML = "Enter a valid email.";
    return;
  }

  try {
    const response = await fetch("/user/login", {
      method: "POST",
      headers: {
        "Content-Type": "application/json",
      },
      body: JSON.stringify({
        email: email,
        password: password,
      }),
    });
    
    // console.log(response.status);
    
    if (!response.ok) {
      // console.error("Error occurred with token");
      // alert("Login failed. Please check your credentials.");
    document.getElementById("credError").innerHTML = "Login failed. Please check your credentials.";
      return;
    }
    
    const res = await response.json();
    localStorage.setItem("jwtToken", res.token);
    // console.log(localStorage.getItem("jwtToken"));

    window.location.href = "index.html";
  } catch (e) {
    // console.error(e);
    alert("An error occurred during login. Please try again later.");
  }
}