/**
 * 【職責】把「範例 ⇄ 程式 對照」表裡的 <code data-ref="pkg.Class#method"> 轉成 Javadoc 連結並顯示 Class#method。
 * 【技巧】只靠 data-ref 單一來源；Javadoc 路徑 = /docs/javadoc/com/trading/blockchain/<pkg>/<Class>.html。
 * 【概念】對照表是教學 VIEW；方法名以程式為準（改名後請同步 index.html 的 data-ref 與 code-trace.json）。
 */
(function () {
  var BASE = '/docs/javadoc/com/trading/blockchain/';
  document.querySelectorAll('code[data-ref]').forEach(function (el) {
    var ref = el.getAttribute('data-ref');
    var hash = ref.indexOf('#');
    var cls = hash >= 0 ? ref.slice(0, hash) : ref;
    var method = hash >= 0 ? ref.slice(hash + 1) : '';
    var dot = cls.lastIndexOf('.');
    var pkg = cls.slice(0, dot);
    var name = cls.slice(dot + 1);
    var a = document.createElement('a');
    a.href = BASE + pkg + '/' + name + '.html';
    a.target = '_blank';
    a.rel = 'noopener';
    a.title = 'com.trading.blockchain.' + ref + '（開 Javadoc）';
    a.textContent = name + (method ? '#' + method : '');
    el.textContent = '';
    el.appendChild(a);
  });
})();
