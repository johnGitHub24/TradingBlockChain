// SPDX-License-Identifier: MIT
pragma solidity ^0.8.24;

/**
 * 【職責】教學用簡易錢包合約：deposit / transfer + Transfer 事件。
 * 【概念】非正式 USDC／託管錢包；正式金融合約需存取控制、重入防護、暫停、審計。
 * 【技巧】餘額存在 mapping；transfer 以 msg.sender 為 from（不可由 API 任意偽造 from）。
 */
contract SimpleWallet {
    mapping(address => uint256) public balances;

    event Transfer(address indexed from, address indexed to, uint256 amount);
    event Deposit(address indexed account, uint256 amount);

    function deposit() external payable {
        require(msg.value > 0, "Invalid amount");
        balances[msg.sender] += msg.value;
        emit Deposit(msg.sender, msg.value);
    }

    function transfer(address to, uint256 amount) external {
        require(to != address(0), "Invalid address");
        require(amount > 0, "Invalid amount");
        require(balances[msg.sender] >= amount, "Insufficient balance");

        balances[msg.sender] -= amount;
        balances[to] += amount;

        emit Transfer(msg.sender, to, amount);
    }

    function balanceOf(address account) external view returns (uint256) {
        return balances[account];
    }
}
