// Older WebViews accept a replacement stylesheet list but freeze the array cubing.js edits.
(function () {
  var sheets = Object.getOwnPropertyDescriptor(ShadowRoot.prototype, "adoptedStyleSheets");
  if (!sheets || !Object.isFrozen(document.adoptedStyleSheets)) {
    return;
  }
  Object.defineProperty(ShadowRoot.prototype, "adoptedStyleSheets", {
    configurable: true,
    set: sheets.set,
    get: function () {
      var root = this;
      var list = sheets.get.call(root).slice();
      ["push", "splice"].forEach(function (method) {
        list[method] = function () {
          var result = Array.prototype[method].apply(list, arguments);
          sheets.set.call(root, list);
          return result;
        };
      });
      return list;
    }
  });
})();
