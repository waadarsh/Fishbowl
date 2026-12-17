// Added to Jellyfin's "Select Path" window: buttons for Pocketfin's folders, and folder
// suggestions while a path is typed. The argument is a list of [label, path].
(function (shortcuts) {
  if (window.pocketfinPicker) return;
  window.pocketfinPicker = true;
  var latest = 0;

  function chip(label, path, input) {
    var button = document.createElement('button');
    button.type = 'button';
    button.textContent = label;
    button.style.cssText = 'font:inherit;color:inherit;background:transparent;border:1px solid #8f90a4;'
        + 'border-radius:999px;padding:.5em 1em;margin:0 .5em .5em 0;';
    // Keeps the box focused, so Jellyfin does not first try to open the half-typed path
    button.addEventListener('mousedown', function (e) { e.preventDefault(); });
    button.addEventListener('click', function () {
      latest++;
      input.value = path;
      input.dispatchEvent(new Event('change', { bubbles: true })); // Jellyfin opens the folder
      input.blur();
      var box = input.pocketfinSuggestions;
      if (box) box.textContent = '';
    });
    return button;
  }

  function suggest(input) {
    var box = input.pocketfinSuggestions;
    var typed = input.value;
    var slash = typed.lastIndexOf('/');
    var request = ++latest;
    if (slash < 0 || !window.ApiClient) { box.textContent = ''; return; }
    var parent = typed.slice(0, slash) || '/';
    var start = typed.slice(slash + 1).toLowerCase();
    window.ApiClient.getDirectoryContents(parent, { includeDirectories: true }).then(function (entries) {
      if (request !== latest) return; // an answer for something typed earlier
      box.textContent = '';
      entries.filter(function (entry) {
        return entry.Name.toLowerCase().indexOf(start) === 0 && (start !== '' || entry.Name.charAt(0) !== '.');
      }).slice(0, 8).forEach(function (entry) {
        box.appendChild(chip(entry.Name, entry.Path, input));
      });
    }, function () {
      if (request === latest) box.textContent = '';
    });
  }

  function add() {
    var input = document.getElementById('txtDirectoryPickerPath');
    if (!input || input.pocketfinSuggestions || input.readOnly) return;
    var row = input.closest('.inputContainer');
    if (!row) return;
    var buttons = document.createElement('div');
    shortcuts.forEach(function (s) { buttons.appendChild(chip(s[0], s[1], input)); });
    var suggestions = document.createElement('div');
    input.pocketfinSuggestions = suggestions;
    row.parentNode.insertBefore(buttons, row);
    row.parentNode.insertBefore(suggestions, row.nextSibling);
    input.addEventListener('input', function () { suggest(input); });
  }

  new MutationObserver(add).observe(document.documentElement, { childList: true, subtree: true });
  add();
})
