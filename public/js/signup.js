const signupBtn = document.getElementById("signup.btn");
signupBtn.addEventListener("click", signup);

async function signup() {
  const email = document.getElementById("signup.email.input").value;
  const password = document.getElementById("signup.password.input").value;
  const name = document.getElementById("signup.name.input").value;
  const verifyPassword = document.getElementById("signup.repeatpassword.input").value;

  // Basic validation
  if (!email || !password || !name) {
    console.error("Name, email, and password are required.");
    alert("Name, email, and password are required.");
    return;
  }
  if (password !== verifyPassword) {
    alert("check your password and verify password") ;
    return;
  }
  if (password.length <8 ) {
    alert("your password should be of 8 characters or more") ;
    return;
  }

  // Email format validation
  const emailPattern = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;
  if (!emailPattern.test(email)) {
    console.error("Invalid email format.");
    alert("Please enter a valid email address.");
    return;
  }

  try {
    const response = await fetch("/user/register", {
      method: "POST",
      headers: {
        "Content-Type": "application/json",
      },
      body: JSON.stringify({
        email: email,
        password: password,
        name: name,
      }),
    });

    console.log(response.status);

    if (!response.ok) {
      console.error("Error occurred during signup");
      alert("Signup failed. Please check your details and try again.");
      return;
    }

    const res = await response.json();
    console.log(res);
    localStorage.setItem("jwtToken", res.accessToken);
    window.location.href = "index.html";
  } catch (e) {
    console.error(e);
    alert("An error occurred during signup. Please try again later.");
  }
}
