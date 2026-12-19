if (new URLSearchParams(window.location.search).has("error")) {
  const p = document.getElementById("erreur");
  p.textContent = "E-mail ou mot de passe incorrect.";
  p.hidden = false;
}