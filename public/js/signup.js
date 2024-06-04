const signupBtn = document.getElementById("signup.btn");
signupBtn.addEventListener("click", signup);

async function signup() {
  document.getElementById("emailE").innerHTML = "";
  document.getElementById("nameE").innerHTML = "";
  document.getElementById("passwordE").innerHTML = "";
  document.getElementById("rePasswordE").innerHTML = "";

  const email = document.getElementById("signup.email.input").value;
  const password = document.getElementById("signup.password.input").value;
  const name = document.getElementById("signup.name.input").value;
  const verifyPassword = document.getElementById("signup.repeatpassword.input").value;

  // Basic validation
  if (!email || !password || !name) {
    // console.error("Name, email, and password are required.");
    document.getElementById("emailE").innerHTML = "email must be filled";
    document.getElementById("nameE").innerHTML = "name must be filled";
    document.getElementById("passwordE").innerHTML = "password must be filled";
    document.getElementById("rePasswordE").innerHTML = "repeat password must be filled";
    return;
  }

    // Email format validation
    const emailPattern = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;
    if (!emailPattern.test(email)) {
      console.error("Invalid email format.");
      document.getElementById("emailE").innerHTML = "Please enter a valid email address.";
  
      return;
    }

  if (password !== verifyPassword) {
    document.getElementById("rePasswordE").innerHTML = "password not equal verify password";
    return;
  }
  if (password.length <8 ) {
    document.getElementById("passwordE").innerHTML = "your password should be of 8 characters or more";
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